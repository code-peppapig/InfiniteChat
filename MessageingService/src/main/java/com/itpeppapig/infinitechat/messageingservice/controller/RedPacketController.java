package com.itpeppapig.infinitechat.messageingservice.controller;

import com.itpeppapig.infinitechat.messageingservice.common.Result;
import com.itpeppapig.infinitechat.messageingservice.data.receiveRedPackage.ReceiveRedPacketRequest;
import com.itpeppapig.infinitechat.messageingservice.data.receiveRedPackage.ReceiveRedPacketResponse;
import com.itpeppapig.infinitechat.messageingservice.data.getRedPacket.RedPacketResponse;
import com.itpeppapig.infinitechat.messageingservice.data.senRedPackage.SendRedPacketRequest;
import com.itpeppapig.infinitechat.messageingservice.data.senRedPackage.SendRedPacketResponse;
import com.itpeppapig.infinitechat.messageingservice.service.GetRedPacketService;
import com.itpeppapig.infinitechat.messageingservice.service.RedPacketReceiveService;
import com.itpeppapig.infinitechat.messageingservice.service.RedPacketService;
import com.itpeppapig.infinitechat.messageingservice.util.PreventDuplicateSubmit;
import lombok.SneakyThrows;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/chat/redPacket")
public class RedPacketController {
    @Autowired
    private RedPacketService redPacketService;

    @Autowired
    private RedPacketReceiveService redPacketReceiveService;

    @Autowired
    private GetRedPacketService getRedPacketService;

    @SneakyThrows
    @PreventDuplicateSubmit // 防止重复提交
    @PostMapping("/send")
    public Result<SendRedPacketResponse> sendRedPacket(@RequestBody SendRedPacketRequest request) {
        SendRedPacketResponse response = redPacketService.sendRedPacket(request);

        return Result.OK(response);
    }

    @SneakyThrows
    @PostMapping("/receive")
    public Result<ReceiveRedPacketResponse> receiveRedPacket(@RequestBody ReceiveRedPacketRequest request) {
        ReceiveRedPacketResponse response = redPacketReceiveService.receiveRedPacket(request.getUserId(), request.getRedPacketId());

        return Result.OK(response);
    }

    @GetMapping("/{redPacketId}")
    public Result<RedPacketResponse> getRedPacket(@PathVariable Long redPacketId,
                                                  @RequestParam(required = false) Long userId,
                                                  @RequestParam(defaultValue = "1") Integer pageNum,
                                                  @RequestParam(defaultValue = "10") Integer pageSize) {

        RedPacketResponse response = getRedPacketService.getRedPacketDetails(redPacketId, userId, pageNum, pageSize);

        return Result.OK(response);
    }
}