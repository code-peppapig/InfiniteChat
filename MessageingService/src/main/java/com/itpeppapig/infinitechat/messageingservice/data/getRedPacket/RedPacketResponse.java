package com.itpeppapig.infinitechat.messageingservice.data.getRedPacket;

import com.itpeppapig.infinitechat.messageingservice.data.receiveRedPackage.RedPacketUser;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

import java.math.BigDecimal;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
public class RedPacketResponse {

    private List<RedPacketUser> list;

    private String senderName;

    private String senderAvatar;

    /**
     * 红包封面文案
     */
    private String redPacketWrapperText;

    /**
     * 红包类型：1普通红包，2拼手气红包
     */
    private Integer redPacketType;

    /**
     * 红包总金额
     */
    private BigDecimal totalAmount;

    /**
     * 红包总个数
     */
    private Integer totalCount;

    /**
     * 剩余金额
     */
    private BigDecimal remainingAmount;

    /**
     * 剩余个数
     */
    private Integer remainingCount;

    /**
     * 状态：0正常,1未领取完，2已领取完，3已过期
     */
    private Integer status;

    /**
     * 当前查询用户是否已领取过。前端打开红包时靠它决定显示「开」还是「已领取」，
     * 不能只看本地缓存——换设备/清缓存后就丢了。
     */
    private Boolean myReceived;

    /**
     * 当前用户已领取的金额，未领取时为 null
     */
    private BigDecimal myReceivedAmount;

    public RedPacketResponse(Integer status) {
        this.status = status;
    }
}
