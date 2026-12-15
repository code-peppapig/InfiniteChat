package com.itpeppapig.infinitechat.realtimecommunicationservice.controller;

import com.itpeppapig.infinitechat.realtimecommunicationservice.common.Result;
import com.itpeppapig.infinitechat.realtimecommunicationservice.data.ReceiveMessage.ReceiveMessageRequest;
import com.itpeppapig.infinitechat.realtimecommunicationservice.data.ReceiveMessage.ReceiveMessageResponse;
import com.itpeppapig.infinitechat.realtimecommunicationservice.service.RcvMsgServer;
import com.itpeppapig.infinitechat.realtimecommunicationservice.websocket.ChannelManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/message")
@Slf4j
@RequiredArgsConstructor
public class RcvMsgController {
    @Autowired
    private RcvMsgServer  rcvMsgServer;

    @PostMapping("/user")
    public Result<ReceiveMessageResponse> receiveMessage(@RequestBody ReceiveMessageRequest request){
        ReceiveMessageResponse response = rcvMsgServer.receiveMessage(request);

        return Result.OK(response);
    }

    // 查询一批用户的在线状态。
    // 判据是 Netty 上还有没有活跃连接（同一账号多端时只要有一端在线就算在线）。
    // 前端用来在聊天窗口显示对方「在线/离线」，注意这是本机内存里的连接表，
    // 将来如果 Netty 多实例部署，需要改成查 Redis 里的路由记录。
    @GetMapping("/online")
    public Result<Map<String, Boolean>> onlineStatus(@RequestParam("userIds") String userIds) {
        Map<String, Boolean> result = new LinkedHashMap<>();
        if (userIds != null) {
            for (String raw : userIds.split(",")) {
                String uid = raw.trim();
                if (uid.isEmpty()) {
                    continue;
                }
                result.put(uid, ChannelManager.getConnectionCount(uid) > 0);
            }
        }

        return Result.OK(result);
    }
}