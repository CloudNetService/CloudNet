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

import eu.cloudnetservice.driver.impl.network.NetworkConstants;
import eu.cloudnetservice.driver.impl.network.netty.NettyUtil;
import eu.cloudnetservice.driver.impl.network.netty.buffer.NettyImmutableDataBuf;
import eu.cloudnetservice.driver.network.protocol.BasePacket;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.ByteToMessageDecoder;
import java.util.List;
import java.util.UUID;
import lombok.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * An internal implementation of the packet decoder used for client to server communication. This decoder reverses the
 * encoding steps done in {@link NettyPacketEncoder} while ensuring that the channel is open and data was transferred to
 * the component before starting the decoding process.
 * <p>
 * A packet always contains the following data:
 * <ol>
 *   <li>The numeric id of the channel being sent to, by default a var int.
 *   <li>An optional query unique id if the packet is a query.
 *   <li>The data transferred to this component, might be empty.
 * </ol>
 *
 * @since 4.0
 */
public final class NettyPacketDecoder extends ByteToMessageDecoder {

  private static final Logger LOGGER = LoggerFactory.getLogger(NettyPacketDecoder.class);

  /**
   * {@inheritDoc}
   */
  @Override
  protected void decode(@NonNull ChannelHandlerContext ctx, @NonNull ByteBuf in, @NonNull List<Object> out) {
    try {
      // packet must be prefixed with our magic header to distinguish it from other, similar
      // protocols (e.g., the minecraft protocol uses the same framing as we do)
      var magic = in.readableBytes() > 3 ? in.readMedium() : 0;
      if (magic != NetworkConstants.MAGIC_PACKET_HEADER) {
        ctx.channel().close();
        LOGGER.warn(
          "Received invalid packet from {} (not prefixed by magic header), closing connection",
          ctx.channel().remoteAddress());
        return;
      }

      // read the required base data from the buffer
      var channel = NettyUtil.readVarInt(in);
      var prioritized = in.readBoolean();
      var queryUniqueId = in.readBoolean() ? new UUID(in.readLong(), in.readLong()) : null;

      // extract the body
      var bodyLength = NettyUtil.readVarInt(in);
      var body = NettyImmutableDataBuf.readFrom(in, bodyLength);

      // construct the packet
      var packet = new BasePacket(channel, prioritized, body);
      packet.uniqueId(queryUniqueId);
      body.buffer().touch(packet.toString()); // hint to the constructed packet for leak debugging

      out.add(packet);
    } catch (Exception exception) {
      LOGGER.error("Exception decoding packet from {}", ctx.channel().localAddress(), exception);
    } finally {
      // ByteToMessageDecoder will start cumulating if there are remaining bytes in the buffer, we
      // don't want that - just discard left-over bytes in the buffer (should only happen in case of
      // a decoding failure as not everything was read in that case)
      var remainingReadableBytes = in.readableBytes();
      if (remainingReadableBytes > 0) {
        in.skipBytes(remainingReadableBytes);
      }
    }
  }
}
