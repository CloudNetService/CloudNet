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
import eu.cloudnetservice.driver.impl.network.netty.NettyUtil;
import eu.cloudnetservice.driver.impl.network.object.DefaultObjectMapper;
import eu.cloudnetservice.driver.network.buffer.DataBuf;
import io.netty.buffer.ByteBuf;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.function.BiConsumer;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

/**
 * Represents the default implementation of a mutable data buf, wrapping a netty byte buffer.
 *
 * @since 4.0
 */
public final class NettyMutableDataBuf extends NettyImmutableDataBuf implements DataBuf.Mutable {

  /**
   * Constructs a new mutable data buf instance.
   *
   * @param buffer the netty buffer to wrap.
   * @throws NullPointerException     if the given buffer is null.
   * @throws IllegalArgumentException if the given buffer is read-only.
   */
  public NettyMutableDataBuf(@NonNull ByteBuf buffer) {
    Preconditions.checkArgument(!buffer.isReadOnly(), "buffer must not be read-only");
    super(buffer);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public @NonNull DataBuf.Mutable writeBoolean(boolean b) {
    this.buffer().writeBoolean(b);
    return this;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public @NonNull DataBuf.Mutable writeInt(int integer) {
    this.buffer().writeInt(integer);
    return this;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public @NonNull DataBuf.Mutable writeByte(byte b) {
    this.buffer().writeByte(b);
    return this;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public @NonNull DataBuf.Mutable writeShort(short s) {
    this.buffer().writeShort(s);
    return this;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public @NonNull DataBuf.Mutable writeLong(long l) {
    this.buffer().writeLong(l);
    return this;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public @NonNull DataBuf.Mutable writeFloat(float f) {
    this.buffer().writeFloat(f);
    return this;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public @NonNull DataBuf.Mutable writeDouble(double d) {
    this.buffer().writeDouble(d);
    return this;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public @NonNull DataBuf.Mutable writeChar(char c) {
    this.buffer().writeChar(c);
    return this;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public @NonNull DataBuf.Mutable writeByteArray(byte[] b) {
    return this.writeByteArray(b, b.length);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public @NonNull DataBuf.Mutable writeByteArray(byte[] b, int amount) {
    var sizeBytes = NettyUtil.varIntBytes(amount);
    var target = this.buffer();
    target.ensureWritable(sizeBytes + amount);
    NettyUtil.writeVarInt(target, amount);
    target.writeBytes(b, 0, amount);
    return this;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public @NonNull DataBuf.Mutable writeUniqueId(@NonNull UUID uuid) {
    this.buffer().ensureWritable(Long.BYTES * 2);
    return this.writeLong(uuid.getMostSignificantBits()).writeLong(uuid.getLeastSignificantBits());
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public @NonNull DataBuf.Mutable writeString(@NonNull String string) {
    var bytes = string.getBytes(StandardCharsets.UTF_8);
    return this.writeByteArray(bytes);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public @NonNull DataBuf.Mutable writeDataBuf(@NonNull DataBuf buf) {
    buf.startTransaction();
    try {
      var readableBytes = buf.readableBytes();
      var sizeBytes = NettyUtil.varIntBytes(readableBytes);
      var target = this.buffer();
      target.ensureWritable(sizeBytes + readableBytes);
      NettyUtil.writeVarInt(target, readableBytes);
      target.writeBytes(((NettyImmutableDataBuf) buf).buffer());
    } finally {
      buf.redoTransaction().release();
    }

    return this;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public @NonNull DataBuf.Mutable writeObject(@Nullable Object obj) {
    return DefaultObjectMapper.DEFAULT_MAPPER.writeObject(this, obj);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public @NonNull <T> Mutable writeNullable(@Nullable T object, @NonNull BiConsumer<Mutable, T> handlerWhenNonNull) {
    this.writeBoolean(object != null);
    if (object != null) {
      handlerWhenNonNull.accept(this, object);
    }
    return this;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public @NonNull DataBuf.Mutable ensureWriteable(int bytes) {
    this.buffer().ensureWritable(bytes);
    return this;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public int writeableBytes() {
    return this.buffer().writableBytes();
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public int writerOffset() {
    return this.buffer().writerIndex();
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public @NonNull DataBuf writerOffset(int offset) {
    this.buffer().writerIndex(offset);
    return this;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public @NonNull DataBuf advanceWriterOffset(int delta) {
    var buf = this.buffer();
    buf.writerIndex(buf.writerIndex() + delta);
    return this;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public @NonNull ByteBuffer writeableNioBuffer() {
    var buf = this.buffer();
    return buf.nioBuffer(0, buf.capacity()).position(buf.writerIndex());
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public @NonNull DataBuf asImmutable() {
    return new NettyImmutableDataBuf(this);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public @NonNull String toString() {
    return "NettyMutableDataBuf[buffer=" + (this.accessible() ? this.buffer() : "released") + "]";
  }
}
