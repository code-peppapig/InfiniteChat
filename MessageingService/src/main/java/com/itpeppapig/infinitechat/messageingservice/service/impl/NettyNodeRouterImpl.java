package com.itpeppapig.infinitechat.messageingservice.service.impl;

import com.itpeppapig.infinitechat.messageingservice.model.NettyNode;
import com.itpeppapig.infinitechat.messageingservice.service.NettyNodeRouter;
import com.itpeppapig.infinitechat.messageingservice.util.ConsistentHash;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * 基于一致性哈希的 Netty 节点路由。
 *
 * <p>节点列表优先取 Redis 里由各 Netty 实例自己登记的地址
 * （{@code netty:nodes}，内容是 ip:port），拿不到再退回 Nacos 服务发现。
 *
 * <p>为什么不直接用 Nacos 的实例地址：Nacos 登记的 IP 是客户端连 Nacos 时
 * 由操作系统挑的网卡地址，多网卡机器上可能选到虚拟网卡，别的服务访问不到；
 * 而 Redis 里 {@code user:session:*} 登记的在线地址是能访问的那个。
 * 两边不一致，一致性哈希算出来的节点就对不上实际在线节点。
 * 统一用 Netty 实例自己登记的地址，才能保证「哈希归属节点」和「实际推送地址」是同一个。
 *
 * <p>哈希环重建时是「先建好新的环再整体替换」，不会把正在被读的那张环改坏。
 */
@Slf4j
@Service
public class NettyNodeRouterImpl implements NettyNodeRouter {

    /** Nacos 上的实时通信服务名 */
    public static final String RTC_SERVICE_NAME = "RealTimeCommunicationService";

    /** Redis 里存放 Netty 节点地址的集合（由各 Netty 实例自己登记） */
    public static final String NETTY_NODES = "netty:nodes";

    /** 节点列表缓存时长：30 秒 */
    private static final long CACHE_MILLIS = 30_000L;

    @Autowired
    private DiscoveryClient discoveryClient;

    @Autowired
    private RedisTemplate<String, String> redisTemplate;

    /** 当前生效的哈希环（整体替换，不做原地修改） */
    private volatile ConsistentHash<NettyNode> ring = new ConsistentHash<>();

    /** 当前生效的节点列表 */
    private volatile List<NettyNode> nodeList = Collections.emptyList();

    /** 上次刷新时间 */
    private volatile long lastRefreshTime = 0L;

    @Override
    public NettyNode locate(String userId) {
        if (userId == null || userId.isEmpty()) {
            return null;
        }
        ConsistentHash<NettyNode> current = ring;
        if (current.ringSize() == 0) {
            // 缓存还没建起来（第一次调用或刚启动），同步刷一次
            refresh();
            current = ring;
        }
        return current.getNode(userId);
    }

    @Override
    public List<NettyNode> nodes() {
        if (nodeList.isEmpty()) {
            refresh();
        }
        return nodeList;
    }

    @Override
    public void refresh() {
        List<NettyNode> fresh = loadFromRedis();
        if (fresh.isEmpty()) {
            fresh = loadFromNacos();
        }

        ConsistentHash<NettyNode> freshRing = new ConsistentHash<>();
        for (NettyNode node : fresh) {
            freshRing.addNode(node);
        }

        // 整体替换：正在读旧环的线程不受影响
        this.ring = freshRing;
        this.nodeList = Collections.unmodifiableList(fresh);
        this.lastRefreshTime = System.currentTimeMillis();
        log.info("Netty 节点路由刷新完成，共 {} 个节点: {}", fresh.size(), fresh);
    }

    /**
     * 从 Redis 里读各 Netty 实例自己登记的地址。
     */
    private List<NettyNode> loadFromRedis() {
        List<NettyNode> nodes = new ArrayList<>();
        try {
            Set<String> members = redisTemplate.opsForSet().members(NETTY_NODES);
            if (members == null) {
                return nodes;
            }
            for (String member : members) {
                NettyNode node = parseNode(member);
                if (node != null) {
                    nodes.add(node);
                }
            }
        } catch (Exception e) {
            log.warn("从 Redis 读取 Netty 节点失败: {}", e.getMessage());
        }
        return nodes;
    }

    /**
     * 退回用 Nacos 服务发现的结果。
     */
    private List<NettyNode> loadFromNacos() {
        List<NettyNode> nodes = new ArrayList<>();
        List<ServiceInstance> instances = discoveryClient.getInstances(RTC_SERVICE_NAME);
        if (instances != null) {
            for (ServiceInstance instance : instances) {
                nodes.add(new NettyNode(instance.getHost(), instance.getPort()));
            }
        }
        return nodes;
    }

    /**
     * 解析 "ip:port"。
     */
    private NettyNode parseNode(String address) {
        if (address == null) {
            return null;
        }
        String text = address.trim();
        if (text.isEmpty()) {
            return null;
        }
        int idx = text.lastIndexOf(':');
        if (idx <= 0 || idx == text.length() - 1) {
            return null;
        }
        try {
            return new NettyNode(text.substring(0, idx), Integer.parseInt(text.substring(idx + 1)));
        } catch (NumberFormatException e) {
            log.warn("无法解析 Netty 节点地址: {}", address);
            return null;
        }
    }

    /**
     * 取节点列表，必要时先刷新。
     */
    public List<NettyNode> currentNodes() {
        if (System.currentTimeMillis() - lastRefreshTime > CACHE_MILLIS) {
            refresh();
        }
        return nodeList;
    }
}
