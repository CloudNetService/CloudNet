/*
 * Copyright 2019-present CloudNetService team & contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package eu.cloudnetservice.node.impl.service.defaults.log;

import eu.cloudnetservice.driver.service.ServiceId;
import eu.cloudnetservice.node.config.Configuration;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

public class ProcessServiceLogCacheConcurrencyTest {

  @Test
  void testConcurrentStopDoesNotThrow() throws Exception {
    var payload = "x".repeat(100_000);

    for (var round = 0; round < 20; round++) {
      var cache = new ProcessServiceLogCache(
        Mockito.mock(Configuration.class),
        Mockito.mock(ServiceId.class),
        Mockito.mock(ProcessServiceLogReadScheduler.class));

      // both readers share one underlying reader that releases two closing threads at the same time
      var barrier = new CyclicBarrier(2);
      var source = new BarrierReader(barrier);
      var outReader = new NonBlockingLineReader(source);
      var errReader = new NonBlockingLineReader(source);

      // buffer log lines in both readers so stop() has content to drain
      var bufferField = NonBlockingLineReader.class.getDeclaredField("stringBuffer");
      bufferField.setAccessible(true);
      ((StringBuilder) bufferField.get(outReader)).append(payload);
      ((StringBuilder) bufferField.get(errReader)).append(payload);

      var outField = ProcessServiceLogCache.class.getDeclaredField("outStreamReader");
      outField.setAccessible(true);
      outField.set(cache, outReader);
      var errField = ProcessServiceLogCache.class.getDeclaredField("errStreamReader");
      errField.setAccessible(true);
      errField.set(cache, errReader);

      var threads = 4;
      var pool = Executors.newFixedThreadPool(threads);
      var ready = new CountDownLatch(threads);
      var start = new CountDownLatch(1);
      var futures = new ArrayList<java.util.concurrent.Future<?>>();
      for (var i = 0; i < threads; i++) {
        futures.add(pool.submit(() -> {
          ready.countDown();
          start.await();
          cache.stop();
          return null;
        }));
      }

      ready.await(10, TimeUnit.SECONDS);
      start.countDown();
      var failure = new AtomicReference<Throwable>();
      for (var future : futures) {
        try {
          future.get(10, TimeUnit.SECONDS);
        } catch (ExecutionException exception) {
          failure.compareAndSet(null, exception.getCause());
        }
      }
      pool.shutdownNow();

      Assertions.assertNull(failure.get(), "concurrent stop threw: " + failure.get());
    }
  }

  private static final class BarrierReader extends Reader {

    private final CyclicBarrier barrier;

    private BarrierReader(CyclicBarrier barrier) {
      this.barrier = barrier;
    }

    @Override
    public int read(char[] cbuf, int off, int len) {
      return -1;
    }

    @Override
    public void close() throws IOException {
      try {
        this.barrier.await(5, TimeUnit.SECONDS);
      } catch (Exception exception) {
        throw new IOException(exception);
      }
    }
  }
}
