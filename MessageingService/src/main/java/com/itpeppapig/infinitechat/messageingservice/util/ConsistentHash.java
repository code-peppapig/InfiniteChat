package com.itpeppapig.infinitechat.messageingservice.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Map;
import java.util.TreeMap;

/**
 * 一致性哈希环，用来回答「某个用户应该由哪台 Netty 节点承载」。
 *
 * <p>普通取模（hash % N）在节点数量变化时会把所有用户重新洗牌，几乎每个人的归属都会变；
 * 一致性哈希把节点铺成一个环，扩缩容时只在环上局部变动，
 * 加一台机器只有环上相邻一小段的用户需要迁移。虚拟节点铺得越多，分布越均匀、迁移越少。
 *
 * <p>实现要点：
 * <ul>
 *   <li>用 MD5 把用户 key 和虚拟节点名字散列到 0 ~ 2^32-1 的环上；</li>
 *   <li>每个物理节点铺 virtualNodeCount 个虚拟节点，避免节点少时分布不均；</li>
 *   <li>查找时取顺时针方向遇到的第一个虚拟节点，落在环尾则绕回环首。</li>
 * </ul>
 *
 * <p>本类所有公开方法都加了锁：路由是读多写少的场景，锁的粒度在一次 TreeMap 查找上，
 * 可以忽略不计，换来的是不用操心并发读写的一致性。
 */
public class ConsistentHash<T> {

    /** 默认虚拟节点数 */
    public static final int DEFAULT_VIRTUAL_NODES = 100;

    /** 每个物理节点在环上铺的虚拟节点数量 */
    private final int virtualNodeCount;

    /** 环：散列值 -> 物理节点 */
    private final TreeMap<Long, T> ring = new TreeMap<>();

    public ConsistentHash() {
        this(DEFAULT_VIRTUAL_NODES);
    }

    public ConsistentHash(int virtualNodeCount) {
        if (virtualNodeCount <= 0) {
            throw new IllegalArgumentException("虚拟节点数必须大于 0");
        }
        this.virtualNodeCount = virtualNodeCount;
    }

    /**
     * 把一个物理节点铺到环上。
     */
    public synchronized void addNode(T node) {
        if (node == null) {
            return;
        }
        for (int i = 0; i < virtualNodeCount; i++) {
            ring.put(hash(nodeKey(node, i)), node);
        }
    }

    /**
     * 把一个物理节点从环上摘掉。
     */
    public synchronized void removeNode(T node) {
        if (node == null) {
            return;
        }
        for (int i = 0; i < virtualNodeCount; i++) {
            ring.remove(hash(nodeKey(node, i)));
        }
    }

    /**
     * 查这个 key 落在哪个节点上。环为空时返回 null。
     */
    public synchronized T getNode(String key) {
        if (ring.isEmpty()) {
            return null;
        }
        long h = hash(key == null ? "" : key);
        Map.Entry<Long, T> entry = ring.ceilingEntry(h);
        if (entry == null) {
            // 落在环尾，顺时针绕回环首
            entry = ring.firstEntry();
        }
        return entry.getValue();
    }

    /** 环上虚拟节点总数 */
    public synchronized int ringSize() {
        return ring.size();
    }

    /** 环上的物理节点数量（去重后） */
    public synchronized int nodeCount() {
        return (int) ring.values().stream().distinct().count();
    }

    /** 每个物理节点的虚拟节点数 */
    public int virtualNodeCount() {
        return virtualNodeCount;
    }

    /** 虚拟节点的命名规则：节点标识 + "#" + 序号 */
    private String nodeKey(T node, int index) {
        return node.toString() + "#" + index;
    }

    /**
     * MD5 取前 4 字节当作 32 位无符号整数。
     * <p>
     * 只取 4 字节是够用的：环上需要的是散列的均匀性，不是密码学强度。
     */
    protected long hash(String key) {
        MessageDigest md5;
        try {
            md5 = MessageDigest.getInstance("MD5");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("MD5 算法不可用", e);
        }
        md5.update(key.getBytes(StandardCharsets.UTF_8));
        byte[] digest = md5.digest();
        long h = ((long) (digest[3] & 0xFF) << 24)
                | ((long) (digest[2] & 0xFF) << 16)
                | ((long) (digest[1] & 0xFF) << 8)
                | (digest[0] & 0xFF);
        return h & 0xFFFFFFFFL;
    }
}
