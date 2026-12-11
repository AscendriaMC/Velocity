/*
 * Copyright (C) 2026 Velocity Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.velocitypowered.proxy.network;

import io.netty.bootstrap.Bootstrap;
import io.netty.bootstrap.BootstrapConfig;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.channel.ChannelFactory;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOption;
import io.netty.channel.ChannelPipeline;
import io.netty.channel.ChannelPromise;
import io.netty.channel.unix.DomainSocketAddress;
import io.netty.handler.codec.ByteToMessageDecoder;
import java.net.ConnectException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Backends inside microVMs, reached over vsock. Firecracker and Cloud Hypervisor
 * expose a guest's vsock ports on the host as one unix socket; a connection to it
 * starts with {@code CONNECT <port>\n}, answered by {@code OK <host port>\n},
 * and then carries the stream to that guest port.
 *
 * <p>In velocity.toml such a backend is {@code vsock+unix:<socket path>:<port>}. The
 * API carries it as an unresolved address whose host is {@code vsock+unix:<path>}.
 */
public final class VsockBackend {

  public static final String PREFIX = "vsock+unix:";
  private static final int MAX_REPLY = 64;

  private VsockBackend() {
  }

  /**
   * Whether {@code address} names a vsock backend.
   *
   * @param address a backend address
   * @return true for {@code vsock+unix:} addresses
   */
  public static boolean isVsock(InetSocketAddress address) {
    return address.isUnresolved() && address.getHostString().startsWith(PREFIX);
  }

  /**
   * Parses {@code vsock+unix:<socket path>:<port>}.
   *
   * @param spec the address as configured
   * @return the address as the API carries it
   */
  public static InetSocketAddress parse(String spec) {
    int colon = spec.lastIndexOf(':');
    if (colon <= PREFIX.length()) {
      throw new IllegalArgumentException("vsock address needs a socket path and a port: " + spec);
    }
    String path = spec.substring(PREFIX.length(), colon);
    int port = Integer.parseInt(spec.substring(colon + 1));
    return InetSocketAddress.createUnresolved(PREFIX + path, port);
  }

  /**
   * Connects to a vsock backend. The returned future completes once the VMM has
   * accepted the {@code CONNECT}, so nothing is written to the backend before
   * the stream reaches the guest port.
   *
   * @param bootstrap the backend bootstrap to base the connection on
   * @param domainSocket the transport's unix domain socket channel
   * @param address a {@code vsock+unix:} address
   * @return a future that completes when the backend stream is open
   */
  public static ChannelFuture connect(Bootstrap bootstrap, ChannelFactory<? extends Channel> domainSocket,
      InetSocketAddress address) {
    String path = address.getHostString().substring(PREFIX.length());
    int port = address.getPort();
    // A clone keeps the TCP channel factory, which netty will not replace.
    BootstrapConfig config = bootstrap.config();
    Bootstrap unix = new Bootstrap()
        .group(config.group())
        .channelFactory(domainSocket)
        .handler(config.handler());
    config.options().forEach((option, value) -> {
      if (option != ChannelOption.TCP_NODELAY && option != ChannelOption.TCP_FASTOPEN_CONNECT) {
        unix.option(unchecked(option), value);
      }
    });
    config.attrs().forEach((key, value) -> unix.attr(unchecked(key), value));
    ChannelFuture connected = unix.connect(new DomainSocketAddress(path));
    ChannelPromise ready = connected.channel().newPromise();
    connected.addListener((ChannelFutureListener) future -> {
      if (!future.isSuccess()) {
        ready.tryFailure(future.cause());
        return;
      }
      Handshake handshake = new Handshake(port, ready);
      ChannelPipeline pipeline = future.channel().pipeline().addFirst("vsock-connect", handshake);
      // From the handshake's context, so the backend's encoders do not frame the line.
      pipeline.context(handshake).writeAndFlush(
          Unpooled.copiedBuffer("CONNECT " + port + "\n", StandardCharsets.US_ASCII));
    });
    return ready;
  }

  @SuppressWarnings("unchecked")
  private static <T> T unchecked(Object value) {
    return (T) value;
  }

  /** Reads the VMM's one-line reply, then gets out of the way. */
  private static final class Handshake extends ByteToMessageDecoder {

    private final int port;
    private final ChannelPromise ready;

    Handshake(int port, ChannelPromise ready) {
      this.port = port;
      this.ready = ready;
    }

    @Override
    protected void decode(ChannelHandlerContext ctx, ByteBuf in, List<Object> out) {
      int end = in.indexOf(in.readerIndex(), in.writerIndex(), (byte) '\n');
      if (end < 0) {
        if (in.readableBytes() > MAX_REPLY) {
          fail(ctx, "no reply line from the VMM");
        }
        return;
      }
      String line = in.readCharSequence(end - in.readerIndex(), StandardCharsets.US_ASCII).toString();
      in.skipBytes(1);
      if (!line.startsWith("OK ")) {
        fail(ctx, "VMM refused vsock port " + port + ": " + line);
        return;
      }
      // Bytes after the reply belong to the backend; removal passes them on.
      ctx.pipeline().remove(this);
      ready.trySuccess();
    }

    @Override
    public void channelInactive(ChannelHandlerContext ctx) throws Exception {
      ready.tryFailure(new ConnectException("vsock port " + port + " closed before the VMM replied"));
      super.channelInactive(ctx);
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
      ready.tryFailure(cause);
      ctx.close();
    }

    private void fail(ChannelHandlerContext ctx, String why) {
      ready.tryFailure(new ConnectException(why));
      ctx.close();
    }
  }
}
