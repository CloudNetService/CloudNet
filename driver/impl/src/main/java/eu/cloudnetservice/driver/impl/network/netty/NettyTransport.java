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

import eu.cloudnetservice.utils.base.LazyConstantSupplier;
import io.netty.channel.Channel;
import io.netty.channel.ChannelFactory;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.IoHandlerFactory;
import io.netty.channel.MultiThreadIoEventLoopGroup;
import io.netty.channel.ServerChannel;
import io.netty.channel.epoll.Epoll;
import io.netty.channel.epoll.EpollIoHandler;
import io.netty.channel.epoll.EpollServerSocketChannel;
import io.netty.channel.epoll.EpollSocketChannel;
import io.netty.channel.kqueue.KQueue;
import io.netty.channel.kqueue.KQueueIoHandler;
import io.netty.channel.kqueue.KQueueServerSocketChannel;
import io.netty.channel.kqueue.KQueueSocketChannel;
import io.netty.channel.nio.NioIoHandler;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.channel.socket.nio.NioSocketChannel;
import io.netty.channel.uring.IoUring;
import io.netty.channel.uring.IoUringIoHandler;
import io.netty.channel.uring.IoUringServerSocketChannel;
import io.netty.channel.uring.IoUringSocketChannel;
import java.util.concurrent.ThreadFactory;
import java.util.function.Supplier;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

/**
 * Holds all supported transport types and functionality to retrieve model instances for servers/clients construction.
 *
 * @since 4.0
 */
public enum NettyTransport {

  IO_URING(
    "io_uring",
    IoUring.isAvailable(),
    true,
    IoUringIoHandler::newFactory,
    IoUringSocketChannel::new,
    IoUringServerSocketChannel::new
  ),
  EPOLL(
    "epoll",
    Epoll.isAvailable(),
    true,
    EpollIoHandler::newFactory,
    EpollSocketChannel::new,
    EpollServerSocketChannel::new
  ),
  KQUEUE(
    "kqueue",
    KQueue.isAvailable(),
    true,
    KQueueIoHandler::newFactory,
    KQueueSocketChannel::new,
    KQueueServerSocketChannel::new
  ),
  NIO(
    "nio",
    true,
    false,
    NioIoHandler::newFactory,
    NioSocketChannel::new,
    NioServerSocketChannel::new
  );

  private final String name;
  private final boolean available;
  private final boolean nativeTransport;
  private final Supplier<IoHandlerFactory> ioHandlerFactory;
  private final ChannelFactory<? extends Channel> clientChannelFactory;
  private final ChannelFactory<? extends ServerChannel> serverChannelFactory;

  /**
   * Constructs a new netty transport instance.
   *
   * @param name                 the display name of the transport.
   * @param available            if the transport is available.
   * @param nativeTransport      if the transport is native.
   * @param ioHandlerFactory     the factory for io handlers.
   * @param clientChannelFactory the factory for client channels.
   * @param serverChannelFactory the factory for server channels.
   * @throws NullPointerException if one of the given parameters is null.
   */
  NettyTransport(
    @NonNull String name,
    boolean available,
    boolean nativeTransport,
    @NonNull Supplier<IoHandlerFactory> ioHandlerFactory,
    @NonNull ChannelFactory<? extends Channel> clientChannelFactory,
    @NonNull ChannelFactory<? extends ServerChannel> serverChannelFactory
  ) {
    this.name = name;
    this.available = available;
    this.nativeTransport = nativeTransport;
    this.ioHandlerFactory = new LazyConstantSupplier<>(ioHandlerFactory);
    this.clientChannelFactory = clientChannelFactory;
    this.serverChannelFactory = serverChannelFactory;
  }

  /**
   * Selects and returns the first available transport. If this method should not return native transports, it currently
   * only returns nio.
   *
   * @param noNative if no native transport should get included into the selection.
   * @return the first available transport.
   * @throws IllegalStateException if no transport is available, should normally never happen.
   */
  public static @NonNull NettyTransport availableTransport(boolean noNative) {
    for (var transport : values()) {
      // ignore native transports if no-native is selected
      if (noNative && transport.nativeTransport()) {
        continue;
      }

      // use the first available transport
      if (transport.available) {
        return transport;
      }
    }

    throw new IllegalStateException("Unable to select an available netty transport!");
  }

  /**
   * Creates a new event loop group of the current selected transport with the supplied amount of threads.
   *
   * @param threads       the amount of threads.
   * @param threadFactory the thread factory to use for event loop threads, null to use the default factory.
   * @return a new event loop group for this transport.
   * @throws IllegalArgumentException if the given number of threads is negative.
   */
  public @NonNull EventLoopGroup createEventLoopGroup(int threads, @Nullable ThreadFactory threadFactory) {
    return new MultiThreadIoEventLoopGroup(threads, threadFactory, this.ioHandlerFactory.get());
  }

  /**
   * Get the display name of the transport.
   *
   * @return the display name.
   */
  public @NonNull String displayName() {
    return this.name;
  }

  /**
   * Get if this transport type is native.
   *
   * @return if this transport type is native.
   */
  public boolean nativeTransport() {
    return this.nativeTransport;
  }

  /**
   * Get the factory for client channels of this transport.
   *
   * @return the factory for client channels of this transport.
   */
  public @NonNull ChannelFactory<? extends Channel> clientChannelFactory() {
    return this.clientChannelFactory;
  }

  /**
   * Get the factory for server channels of this transport.
   *
   * @return the factory for server channels of this transport.
   */
  public @NonNull ChannelFactory<? extends ServerChannel> serverChannelFactory() {
    return this.serverChannelFactory;
  }
}
