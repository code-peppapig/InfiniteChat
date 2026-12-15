package com.itpeppapig.infinitechat.realtimecommunicationservice.websocket;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import javax.annotation.PreDestroy;
import java.net.InetAddress;
import java.util.Set;

/**
 * Netty 节点注册表：把本节点「可以被别的服务推送访问的地址」登记到 Redis。
 *
 * <p>为什么要自己登记，而不是直接用 Nacos 里注册的实例地址：
 * Nacos 登记的 IP 是客户端 SDK 连 Nacos 时由操作系统选出来的网卡地址，
 * 多网卡机器上可能选到虚拟网卡（VMware/Hyper-V/WSL 都会），
 * 那个地址别的服务访问不到，Redis 里登记的在线地址却是能访问的那个。
 * 两者不一致，一致性哈希算出来的节点就会对不上实际在线节点。
 *
 * <p>所以这里统一用 {@link InetAddress#getLocalHost()} 取到的地址，
 * 和 {@link MessageInboundHandler} 写 user:session 时用的是同一个来源。
 */
@Slf4j
@Component
public class NettyNodeRegistry {

    /** Redis 里存放所有 Netty 节点地址的集合 */
    public static final String NETTY_NODES = "netty:nodes";

    @Autowired
    private StringRedisTemplate redisTemplate;

    /** 本节点的 HTTP 端口（推送接口用的端口） */
    @Value("${server.port:8083}")
    private int serverPort;

    /** 本节点的地址，形如 192.168.1.10:8083（由本机实际 IP 决定） */
    private String nodeAddress;

    @PostConstruct
    public void register() {
        try {
            String ip = InetAddress.getLocalHost().getHostAddress();
            nodeAddress = ip + ":" + serverPort;
            redisTemplate.opsForSet().add(NETTY_NODES, nodeAddress);
            log.info("Netty 节点已注册到 Redis: {}", nodeAddress);
        } catch (Exception e) {
            log.error("注册 Netty 节点失败: {}", e.getMessage(), e);
        }
    }

    @PreDestroy
    public void unregister() {
        if (nodeAddress == null) {
            return;
        }
        try {
            redisTemplate.opsForSet().remove(NETTY_NODES, nodeAddress);
            log.info("Netty 节点已从 Redis 注销: {}", nodeAddress);
        } catch (Exception e) {
            log.warn("注销 Netty 节点失败: {}", e.getMessage());
        }
    }

    public String getNodeAddress() {
        return nodeAddress;
    }

    /** 供其他组件读取当前已注册的节点集合 */
    public Set<String> currentNodes() {
        Set<String> members = redisTemplate.opsForSet().members(NETTY_NODES);
        return members == null ? java.util.Collections.emptySet() : members;
    }
}
