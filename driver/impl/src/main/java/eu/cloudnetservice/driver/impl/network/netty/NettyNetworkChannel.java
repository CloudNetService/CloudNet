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

package eu.cloudnetservice.driver.impl.network.netty;

import eu.cloudnetservice.driver.impl.network.DefaultNetworkChannel;
import eu.cloudnetservice.driver.network.HostAndPort;
import eu.cloudnetservice.driver.network.NetworkChannel;
import eu.cloudnetservice.driver.network.NetworkChannelHandler;
import eu.cloudnetservice.driver.network.protocol.Packet;
import eu.cloudnetservice.driver.network.protocol.PacketListenerRegistry;
import io.netty.channel.Channel;
import lombok.NonNull;

/**
 * The default netty based implementation of a network channel.
 *
 * @since 4.0
 */
public final class NettyNetworkChannel extends DefaultNetworkChannel implements NetworkChannel {

  private final Channel channel;
  private volatile boolean closed;

  /**
   * Constructs a new netty network channel instance.
   *
   * @param channel               the netty channel to wrap.
   * @param packetRegistry        the packet registry for this channel.
   * @param handler               the handler to post events to.
   * @param serverAddress         the server address to which the client connected.
   * @param clientAddress         the client address which is assigned to the connection.
   * @param clientProvidedChannel true if the channel is handled by a server, false otherwise.
   * @throws NullPointerException if one of the required constructor paramters is null.
   */
  public NettyNetworkChannel(
    @NonNull Channel channel,
    @NonNull PacketListenerRegistry packetRegistry,
    @NonNull NetworkChannelHandler handler,
    @NonNull HostAndPort serverAddress,
    @NonNull HostAndPort clientAddress,
    boolean clientProvidedChannel
  ) {
    super(packetRegistry, serverAddress, clientAddress, clientProvidedChannel, handler);
    this.channel = channel;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public void sendPacket(@NonNull Packet... packets) {
    for (var packet : packets) {
      this.channel.write(packet);
    }
    this.channel.flush();
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public void sendPacket(@NonNull Packet packet) {
    this.channel.writeAndFlush(packet);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public void sendPacketSync(@NonNull Packet packet) {
    var future = this.channel.writeAndFlush(packet);
    if (!this.channel.eventLoop().inEventLoop()) {
      // only await the future if we're not currently in the event loop
      // as this would deadlock the write operations triggered previously
      try {
        future.await();
      } catch (InterruptedException _) {
        Thread.currentThread().interrupt(); // reset interrupted state
      }
    }
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public boolean writeable() {
    return this.channel.isWritable();
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public boolean active() {
    return this.channel.isActive();
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public boolean closed() {
    return this.closed;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public void close() {
    this.channel.close();
  }

  /**
   * Called when the associated channel is closed.
   *
   * @throws Exception if an exception occurs while posting the close event to the channel handler.
   */
  void handleClose() throws Exception {
    this.closed = true;
    this.queryPacketManager.close();
    this.handler().handleChannelClose(this);
  }
}
