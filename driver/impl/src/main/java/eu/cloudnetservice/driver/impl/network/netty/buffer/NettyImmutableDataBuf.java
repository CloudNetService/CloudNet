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

import eu.cloudnetservice.driver.impl.network.netty.NettyUtil;
import eu.cloudnetservice.driver.impl.network.object.DefaultObjectMapper;
import eu.cloudnetservice.driver.network.buffer.DataBuf;
import io.netty.buffer.ByteBuf;
import java.lang.reflect.Type;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

/**
 * The default implementation of an immutable data buf wrapping a netty byte buf.
 *
 * @since 4.0
 */
public sealed class NettyImmutableDataBuf implements DataBuf permits NettyMutableDataBuf {

  // A pooled ByteBuf may be recycled immediately after release. All views share one
  // CloudNet reference count and own exactly one Netty reference for their lifetime.
  private final AtomicInteger references;
  private final ByteBuf buffer;

  // transaction offset data
  protected int readOffset;
  protected int writeOffset;

  /**
   * Constructs a new netty immutable data buf instance.
   *
   * @param buffer the netty buffer to wrap.
   * @throws NullPointerException     if the given buffer is null.
   */
  public NettyImmutableDataBuf(@NonNull ByteBuf buffer) {
    this.buffer = buffer;
    this.references = new AtomicInteger(1);
  }

  NettyImmutableDataBuf(@NonNull NettyImmutableDataBuf source) {
    this.buffer = source.buffer();
    this.references = source.references;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public boolean readBoolean() {
    return this.buffer().readBoolean();
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public byte readByte() {
    return this.buffer().readByte();
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public int readInt() {
    return this.buffer().readInt();
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public short readShort() {
    return this.buffer().readShort();
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public long readLong() {
    return this.buffer().readLong();
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public float readFloat() {
    return this.buffer().readFloat();
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public double readDouble() {
    return this.buffer().readDouble();
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public char readChar() {
    return this.buffer().readChar();
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public byte[] readByteArray() {
    var buf = this.buffer();
    var bytes = new byte[NettyUtil.readVarInt(buf)];
    buf.readBytes(bytes, 0, bytes.length);
    return bytes;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public @NonNull UUID readUniqueId() {
    return new UUID(this.readLong(), this.readLong());
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public @NonNull String readString() {
    var stringBytes = this.readByteArray();
    return new String(stringBytes, StandardCharsets.UTF_8);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public @NonNull DataBuf readDataBuf() {
    var buf = this.buffer();
    var length = NettyUtil.readVarInt(buf);
    return readFrom(buf, length);
  }

  /**
   * Copies a payload out of a transport buffer with an independent lifetime, including empty payloads.
   *
   * @param source the input buffer.
   * @param length the number of bytes to consume.
   * @return the decoded buffer.
   */
  public static @NonNull NettyImmutableDataBuf readFrom(@NonNull ByteBuf source, int length) {
    if (length < 0 || length > source.readableBytes()) {
      throw new IndexOutOfBoundsException("Invalid payload length " + length);
    }

    return new NettyImmutableDataBuf(NettyDataBufFactory.allocate(length).writeBytes(source, length));
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public byte[] toByteArray() {
    var buf = this.buffer();
    var bytes = new byte[buf.readableBytes()];
    buf.readBytes(bytes, 0, bytes.length);
    return bytes;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public <T> @Nullable T readObject(@NonNull Class<T> type) {
    return DefaultObjectMapper.DEFAULT_MAPPER.readObject(this, type);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public <T> T readObject(@NonNull Type type) {
    return DefaultObjectMapper.DEFAULT_MAPPER.readObject(this, type);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public <T> @Nullable T readNullable(@NonNull Function<DataBuf, T> readerWhenNonNull) {
    return this.readNullable(readerWhenNonNull, null);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public <T> T readNullable(@NonNull Function<DataBuf, T> readerWhenNonNull, T valueWhenNull) {
    var isNonNull = this.readBoolean();
    return isNonNull ? readerWhenNonNull.apply(this) : valueWhenNull;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public int readableBytes() {
    return this.buffer().readableBytes();
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public int readerOffset() {
    return this.buffer().readerIndex();
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public @NonNull DataBuf readerOffset(int offset) {
    this.buffer().readerIndex(offset);
    return this;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public @NonNull DataBuf advanceReaderOffset(int delta) {
    this.buffer().skipBytes(delta);
    return this;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public @NonNull ByteBuffer readableNioBuffer() {
    var buf = this.buffer();
    return buf.nioBuffer(0, buf.writerIndex()).asReadOnlyBuffer().position(buf.readerIndex());
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public @NonNull DataBuf startTransaction() {
    var buf = this.buffer();
    this.readOffset = buf.readerIndex();
    this.writeOffset = buf.writerIndex();
    return this;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public @NonNull DataBuf redoTransaction() {
    var buf = this.buffer();
    buf.readerIndex(this.readOffset);
    if (!buf.isReadOnly()) {
      buf.writerIndex(this.writeOffset);
    }

    return this;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public @NonNull DataBuf.Mutable asMutable() {
    var source = this.buffer();
    var length = source.readableBytes();
    var buf = NettyDataBufFactory.allocate(length).writeBytes(source, source.readerIndex(), length);
    return new NettyMutableDataBuf(buf);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public boolean accessible() {
    return this.references.get() > 0;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public int acquires() {
    return this.references.get();
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public @NonNull DataBuf acquire() {
    int count;
    do {
      count = this.references.get();
      if (count == 0 || count == Integer.MAX_VALUE) {
        throw new IllegalStateException("Cannot acquire buffer with reference count " + count);
      }
    } while (!this.references.compareAndSet(count, count + 1));
    return this;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public void release() {
    if (this.references.getAndUpdate(count -> Math.max(0, count - 1)) == 1) {
      this.buffer.release();
    }
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public void forceRelease() {
    if (this.references.getAndSet(0) > 0) {
      this.buffer.release();
    }
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public void close() {
    this.release();
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public @NonNull String toString() {
    return "NettyImmutableDataBuf[buffer=" + (this.accessible() ? this.buffer() : "released") + "]";
  }

  /**
   * Get the wrapped netty byte buf of this buffer, for internal use only.
   *
   * @return the wrapped netty byte buf.
   */
  public @NonNull ByteBuf buffer() {
    // The caller must own a reference throughout each operation. DataBuf reads and writes
    // are not thread-safe, so only lifetime operations need volatile access to the count.
    if (this.references.getPlain() == 0) {
      throw new IllegalStateException("Buffer already released");
    }
    return this.buffer;
  }
}
