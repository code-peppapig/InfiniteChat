package com.itpeppapig.infinitechat.messageingservice.data.receiveRedPackage;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
public class RedPacketUser {

    /**
     * 领取人 ID，前端用它标出「我」
     */
    private String userId;

    private String userName;

    private String avatar;

    private String receivedAt;

    private BigDecimal amount;
}
