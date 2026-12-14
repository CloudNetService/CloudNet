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

package eu.cloudnetservice.driver.impl.network.netty.codec;

import eu.cloudnetservice.driver.impl.network.netty.NettyUtil;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.ByteToMessageDecoder;
import java.util.List;
import lombok.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class VarInt32FrameDecoder extends ByteToMessageDecoder {

  private static final Logger LOGGER = LoggerFactory.getLogger(VarInt32FrameDecoder.class);

  /**
   * {@inheritDoc}
   */
  @Override
  protected void decode(@NonNull ChannelHandlerContext ctx, @NonNull ByteBuf in, @NonNull List<Object> out) {
    // ensure that the channel we're reading from is still open
    if (!ctx.channel().isActive()) {
      return;
    }

    // try to read the full message length from the buffer, continue cumulation if we've read nothing
    var initialReaderOffset = in.readerIndex();
    var packetLength = NettyUtil.readVarIntOrNull(in);
    if (packetLength == null || initialReaderOffset == in.readerIndex()) {
      in.readerIndex(initialReaderOffset);
      return;
    }

    // check if the encoded packet length is valid, close the connection otherwise as there is no
    // clear path how a valid state can be restored in this particular case
    if (packetLength <= 0) {
      ctx.channel().close();
      LOGGER.warn(
        "Received packet with invalid length {} from {}, closing connection",
        packetLength, ctx.channel().remoteAddress());
      return;
    }

    // check if we've cumulated the entire packet length already
    if (in.readableBytes() >= packetLength) {
      out.add(in.readRetainedSlice(packetLength));
    } else {
      in.readerIndex(initialReaderOffset);
    }
  }
}
