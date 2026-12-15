package com.itpeppapig.infinitechat.messageingservice.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.itpeppapig.infinitechat.messageingservice.data.sendMsg.SendMsgRequest;
import com.itpeppapig.infinitechat.messageingservice.data.sendMsg.SendMsgResponse;
import com.itpeppapig.infinitechat.messageingservice.model.Message;
import org.springframework.stereotype.Service;

@Service
public interface MessageService extends IService<Message> {
    SendMsgResponse sendMessage(SendMsgRequest request);

    /**
     * 解析（或按需创建）两个用户之间的单聊会话 ID。
     * <p>
     * 单聊时前端只传 sessionId=0，消息落库、红包校验都要靠这个方法定位到真正的会话。
     *
     * @param senderId       发送方
     * @param peerId         对方
     * @param createIfAbsent 找不到会话时是否补建
     * @return 会话 ID；无法确定时返回 null
     */
    Long resolveSingleChatSessionId(Long senderId, Long peerId, boolean createIfAbsent);
}