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

import com.google.common.base.Preconditions;
import dev.derklaro.aerogel.auto.annotation.Provides;
import eu.cloudnetservice.driver.impl.network.netty.NettyUtil;
import eu.cloudnetservice.driver.network.buffer.DataBuf;
import eu.cloudnetservice.driver.network.buffer.DataBufFactory;
import eu.cloudnetservice.driver.registry.AutoService;
import io.netty.buffer.ByteBuf;
import jakarta.inject.Singleton;
import lombok.NonNull;

/**
 * An implementation (and currently the default one) of a data buf factory wrapping netty byte buffers.
 *
 * @see DataBufFactory#defaultFactory()
 * @since 4.0
 */
@Singleton
@Provides(DataBufFactory.class)
@AutoService(services = DataBufFactory.class, name = "netty")
public class NettyDataBufFactory implements DataBufFactory {

  public static final NettyDataBufFactory INSTANCE = new NettyDataBufFactory();

  /**
   * Creates a new instance of this factory. This method is protected to allow developers to create their own variant of
   * this factory. In normal cases {@link DataBufFactory#defaultFactory()} should be used to obtain the instance of this
   * factory.
   */
  public NettyDataBufFactory() {
  }

  static @NonNull ByteBuf allocate(int size) {
    return NettyUtil.selectedBufferAllocator().directBuffer(size);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public @NonNull DataBuf.Mutable createEmpty() {
    return this.createWithExpectedSize(128);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public @NonNull DataBuf fromBytes(byte[] bytes) {
    return new NettyImmutableDataBuf(allocate(bytes.length).writeBytes(bytes));
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public @NonNull DataBuf copyOf(@NonNull DataBuf dataBuf) {
    Preconditions.checkArgument(dataBuf instanceof NettyImmutableDataBuf, "Factory only supports netty data buf copy");

    // create a full copy of the buffer
    var buffer = ((NettyImmutableDataBuf) dataBuf).buffer();
    return new NettyImmutableDataBuf(allocate(buffer.writerIndex()).writeBytes(buffer, 0, buffer.writerIndex()));
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public @NonNull DataBuf.Mutable mutableCopyOf(@NonNull DataBuf dataBuf) {
    Preconditions.checkArgument(dataBuf instanceof NettyImmutableDataBuf, "Factory only supports netty data buf copy");

    // create a full copy of the buffer
    var buffer = ((NettyImmutableDataBuf) dataBuf).buffer();
    return new NettyMutableDataBuf(allocate(buffer.writerIndex()).writeBytes(buffer, 0, buffer.writerIndex()));
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public @NonNull DataBuf.Mutable createWithExpectedSize(int byteSize) {
    return new NettyMutableDataBuf(allocate(byteSize));
  }
}
