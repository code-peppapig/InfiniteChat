package com.itpeppapig.infinitechat.messageingservice.service;

import com.itpeppapig.infinitechat.messageingservice.model.NettyNode;

import java.util.List;

/**
 * Netty 节点路由：用一致性哈希决定「用户应该落在哪台 Netty 节点上」。
 */
public interface NettyNodeRouter {

    /**
     * 查这个用户按一致性哈希应该落在哪台节点上。环上没有节点时返回 null。
     */
    NettyNode locate(String userId);

    /**
     * 当前所有存活的 Netty 节点。
     */
    List<NettyNode> nodes();

    /**
     * 强制刷新节点列表（正常情况下由缓存过期自动刷新）。
     */
    void refresh();
}
