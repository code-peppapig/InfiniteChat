package com.itpeppapig.infinitechat.realtimecommunicationservice.data.ReceiveMessage;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 推送响应。
 * <p>
 * 原来是个空类，Jackson 序列化时会抛
 * `No serializer found for class ... and no properties discovered to create BeanSerializer`，
 * 导致推送接口返回 500（消息其实已经推下去了，但调用方以为失败）。这里补两个字段。
 */
@Data
@Accessors(chain = true)
public class ReceiveMessageResponse {

    /**
     * 本次推送成功下发的连接数
     */
    private Integer pushedCount = 0;

    private Boolean success = true;
}
