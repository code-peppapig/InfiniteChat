package com.itpeppapig.infinitechat.messageingservice.model;

import java.util.Objects;

/**
 * 一个 Netty（实时通信）节点。
 *
 * <p>用 host + port 作为身份标识：既能在一致性哈希环上做节点 key（toString 稳定），
 * 也能直接拼出推送用的地址。
 */
public class NettyNode {

    private String host;

    private int port;

    public NettyNode() {
    }

    public NettyNode(String host, int port) {
        this.host = host;
        this.port = port;
    }

    public String getHost() {
        return host;
    }

    public void setHost(String host) {
        this.host = host;
    }

    public int getPort() {
        return port;
    }

    public void setPort(int port) {
        this.port = port;
    }

    /** 节点地址，形如 192.168.1.10:8083 */
    public String address() {
        return host + ":" + port;
    }

    /** 推送用的基础地址 */
    public String url() {
        return "http://" + address();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof NettyNode)) {
            return false;
        }
        NettyNode other = (NettyNode) o;
        return port == other.port && Objects.equals(host, other.host);
    }

    @Override
    public int hashCode() {
        return Objects.hash(host, port);
    }

    @Override
    public String toString() {
        return address();
    }
}
