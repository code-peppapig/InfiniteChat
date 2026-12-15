package com.itpeppapig.infinitechat.realtimecommunicationservice.websocket;

import io.netty.channel.ChannelHandler.Sharable;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.handler.codec.http.FullHttpRequest;
import io.netty.handler.codec.http.QueryStringDecoder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.List;
import java.util.Optional;

/**
 * 握手阶段把 token / userUuid 存进 Channel 属性。
 * <p>
 * 原来的实现只从 HTTP header 取。App 端（uni-app）可以自定义 header 没问题，
 * 但浏览器的 WebSocket API 不支持自定义请求头，H5 端没法带 header，
 * 所以这里同时兼容 query 参数：ws://host:9999/api/v1/netty?token=xxx&userUuid=yyy
 */
@Slf4j
@RequiredArgsConstructor
@Sharable
public class WebSocketTokenAuthHeader extends ChannelInboundHandlerAdapter {
    @Override
    public void channelRead(ChannelHandlerContext ctx, Object msg) throws Exception {
        if (msg instanceof FullHttpRequest){
            FullHttpRequest request = (FullHttpRequest) msg;

            String userUuid = header(request, "userUuid");
            String token = header(request, "token");

            if (userUuid.isEmpty() || token.isEmpty()) {
                QueryStringDecoder decoder = new QueryStringDecoder(request.uri());
                if (userUuid.isEmpty()) {
                    userUuid = queryParam(decoder, "userUuid");
                }
                if (token.isEmpty()) {
                    token = queryParam(decoder, "token");
                }
            }

            NettyUtils.setAttr(ctx.channel(), NettyUtils.TOKEN, token);
            NettyUtils.setAttr(ctx.channel(), NettyUtils.UID, userUuid);

            ctx.pipeline().remove(this);
            ctx.fireChannelRead(request);
        }else {
            ctx.fireChannelRead(msg);
        }
    }

    private String header(FullHttpRequest request, String name) {
        return Optional.ofNullable(request.headers().get(name)).map(CharSequence::toString).orElse("");
    }

    private String queryParam(QueryStringDecoder decoder, String name) {
        List<String> values = decoder.parameters().get(name);
        return (values == null || values.isEmpty()) ? "" : values.get(0);
    }
}
