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

package eu.cloudnetservice.driver.impl.network.netty.buffer;

import io.netty.buffer.Unpooled;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class NettyDataBufTest {

  private static final NettyDataBufFactory FACTORY = NettyDataBufFactory.INSTANCE;

  @Test
  void testDirectCopiesAndReaderOffsets() {
    try (var source = FACTORY.fromBytes(new byte[]{1, 2, 3})) {
      Assertions.assertTrue(source.readableNioBuffer().isDirect());
      source.readByte();
      try (var full = FACTORY.copyOf(source);
        var mutable = FACTORY.mutableCopyOf(source);
        var remaining = source.asMutable()) {
        Assertions.assertTrue(full.readableNioBuffer().isDirect());
        Assertions.assertTrue(mutable.writeableNioBuffer().isDirect());
        Assertions.assertTrue(remaining.writeableNioBuffer().isDirect());
        Assertions.assertEquals(1, full.readByte());
        Assertions.assertEquals(1, mutable.readByte());
        Assertions.assertEquals(2, remaining.readByte());
        Assertions.assertEquals(1, source.readerOffset());
      }
    }
  }

  @Test
  void testReadFromHeapAndEmptyPayload() {
    var input = Unpooled.wrappedBuffer(new byte[]{42});
    try (var payload = NettyImmutableDataBuf.readFrom(input, 1);
      var empty = NettyImmutableDataBuf.readFrom(input, 0)) {
      Assertions.assertTrue(payload.readableNioBuffer().isDirect());
      Assertions.assertTrue(empty.readableNioBuffer().isDirect());
      Assertions.assertEquals(42, payload.readByte());
      Assertions.assertEquals(0, input.readableBytes());
    } finally {
      input.release();
    }
  }

  @Test
  void testReleasedViewsCannotAffectAnotherOwner() {
    var mutable = new NettyMutableDataBuf(NettyDataBufFactory.allocate(32));
    var view = mutable.asImmutable();
    // Keep a second Netty reference to simulate the same ByteBuf being used by another owner.
    var other = mutable.buffer().retain();
    try {
      view.acquire();
      mutable.release();
      Assertions.assertEquals(1, view.acquires());
      view.release();
      Assertions.assertFalse(mutable.accessible());
      mutable.release();
      view.forceRelease();
      Assertions.assertThrows(IllegalStateException.class, view::acquire);
      Assertions.assertThrows(IllegalStateException.class, () -> mutable.writeInt(1));
      Assertions.assertEquals(1, other.refCnt());
    } finally {
      other.release();
    }
  }

  @Test
  void testConcurrentRelease() {
    var mutable = FACTORY.createEmpty();
    var view = mutable.asImmutable();
    IntStream.range(0, 100).forEach(_ -> view.acquire());
    IntStream.range(0, 101).parallel().forEach(index -> {
      if (index == 50) {
        mutable.forceRelease();
      } else {
        view.release();
      }
    });
    Assertions.assertFalse(view.accessible());
    Assertions.assertEquals(0, mutable.acquires());
  }
}
