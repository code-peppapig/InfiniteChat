package com.itpeppapig.infinitechat.messageingservice.data.node;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.List;

/**
 * 「用户落在哪个 Netty 节点」的查询结果。
 */
@Data
@Accessors(chain = true)
public class NettyNodeResponse {

    /** 被查询的用户 ID */
    private String userId;

    /** 一致性哈希算出来的归属节点（host:port），环上没节点时为 null */
    private String hashNode;

    /** Redis 里登记的实际在线节点（host），用户离线时为 null */
    private String onlineNode;

    /** 用户当前是否在线 */
    private Boolean online;

    /** 哈希归属节点与实际在线节点是否一致 */
    private Boolean matched;

    /** 当前所有存活的 Netty 节点 */
    private List<String> nodes;

    /** 每个物理节点铺了几个虚拟节点 */
    private Integer virtualNodes;
}
