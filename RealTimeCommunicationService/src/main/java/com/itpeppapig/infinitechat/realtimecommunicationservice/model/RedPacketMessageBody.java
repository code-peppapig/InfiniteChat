package com.itpeppapig.infinitechat.realtimecommunicationservice.model;

import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
public class RedPacketMessageBody {

    /**
     * 红包 ID（前端凭它调领取接口）
     */
    private String content;

    /**
     * 红包祝福语
     */
    private String redPacketWrapperText;
}
