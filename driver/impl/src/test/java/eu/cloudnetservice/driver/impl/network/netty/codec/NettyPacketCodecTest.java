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

import eu.cloudnetservice.driver.impl.junit.EnableServicesInject;
import eu.cloudnetservice.driver.network.buffer.DataBuf;
import eu.cloudnetservice.driver.network.buffer.DataBufFactory;
import eu.cloudnetservice.driver.network.protocol.BasePacket;
import eu.cloudnetservice.driver.network.protocol.Packet;
import io.netty.buffer.ByteBuf;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

@EnableServicesInject
public class NettyPacketCodecTest {

  @Test
  void testEmptyPayloadLifecycle() {
    var factory = DataBufFactory.defaultFactory();
    try (var outer = factory.createEmpty().writeDataBuf(factory.createEmpty())) {
      var empty = outer.readDataBuf();
      Assertions.assertEquals(0, empty.readableBytes());
      Assertions.assertEquals(1, empty.acquires());
      empty.acquire();
      empty.release();
      Assertions.assertTrue(empty.accessible());
      empty.acquire();
      empty.forceRelease();
      Assertions.assertFalse(empty.accessible());
      empty.release();
      Assertions.assertThrows(IllegalStateException.class, empty::acquire);
    }
  }

  @Test
  void testNettyPacketCodec() {
    var packetChannel = ThreadLocalRandom.current().nextInt();
    DataBuf dataBuf = DataBufFactory.defaultFactory().createEmpty()
      .writeBoolean(true)
      .writeInt(1234)
      .writeDouble(5D);

    var channel = new EmbeddedChannel(
      new VarInt32FrameDecoder(),
      new NettyPacketDecoder(),
      VarInt32FramePrepender.INSTANCE,
      NettyPacketEncoder.INSTANCE);
    try {
      Assertions.assertTrue(channel.writeOutbound(new BasePacket(packetChannel, dataBuf)));
      ByteBuf header = channel.readOutbound();
      ByteBuf payload = channel.readOutbound();
      Assertions.assertFalse(channel.writeInbound(header));
      Assertions.assertTrue(channel.writeInbound(payload));
      Packet packet = channel.readInbound();
      try (var content = packet.content()) {
        Assertions.assertEquals(packetChannel, packet.channel());
        Assertions.assertTrue(content.readBoolean());
        Assertions.assertEquals(1234, content.readInt());
        Assertions.assertEquals(5D, content.readDouble());
      }
    } finally {
      channel.finishAndReleaseAll();
    }
  }
}
