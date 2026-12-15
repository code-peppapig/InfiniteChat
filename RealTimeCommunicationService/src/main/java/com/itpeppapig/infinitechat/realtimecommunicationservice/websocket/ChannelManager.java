package com.itpeppapig.infinitechat.realtimecommunicationservice.websocket;

import io.netty.channel.Channel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 用户与 Netty 连接的映射。
 * <p>
 * 原来一个用户只能保存一条连接：新连接进来会关掉旧的。于是同一个账号开两个窗口
 * （或多标签页、两个浏览器）时，两边会互相踢，而双方都会自动重连，形成
 * 「连上 → 被踢 → 重连」的死循环，界面表现为「已连接 / 未连接」反复闪烁。
 * <p>
 * 现在改成一个用户可以挂多条连接，推送时下发给他的所有在线端。
 */
public class ChannelManager {

    /** 一个用户 → 多条连接（多端同时在线） */
    private static final ConcurrentHashMap<String, Set<Channel>> USER_CHANNELS = new ConcurrentHashMap<>();

    /** 反向索引：连接 → 用户 */
    private static final ConcurrentHashMap<Channel, String> CHANNEL_USER = new ConcurrentHashMap<>();

    public static void addUserChannel(String userUuid, Channel channel) {
        USER_CHANNELS.computeIfAbsent(userUuid, k -> ConcurrentHashMap.newKeySet()).add(channel);
    }

    /**
     * 只移除该用户的一条连接，不影响他的其它端
     */
    public static void removeUserChannel(String userUuid, Channel channel) {
        if (userUuid == null || channel == null) {
            return;
        }
        Set<Channel> channels = USER_CHANNELS.get(userUuid);
        if (channels == null) {
            return;
        }
        channels.remove(channel);
        if (channels.isEmpty()) {
            USER_CHANNELS.remove(userUuid, channels);
        }
    }

    /**
     * 移除该用户的全部连接（退出登录时用）
     */
    public static void removeUserChannel(String userUuid) {
        if (userUuid != null) {
            USER_CHANNELS.remove(userUuid);
        }
    }

    /**
     * 取该用户的任意一条活跃连接。
     * 只关心「这个人是否在线」的调用方用它即可；要给所有端下发请用 {@link #getChannelsByUserId}。
     */
    public static Channel getChannelByUserId(String userUuid) {
        List<Channel> channels = getChannelsByUserId(userUuid);
        return channels.isEmpty() ? null : channels.get(0);
    }

    /**
     * 取该用户当前所有活跃连接
     */
    public static List<Channel> getChannelsByUserId(String userUuid) {
        if (userUuid == null) {
            return Collections.emptyList();
        }
        Set<Channel> channels = USER_CHANNELS.get(userUuid);
        if (channels == null || channels.isEmpty()) {
            return Collections.emptyList();
        }
        List<Channel> active = new ArrayList<>(channels.size());
        for (Channel channel : channels) {
            if (channel.isActive()) {
                active.add(channel);
            }
        }
        return active;
    }

    public static int getConnectionCount(String userUuid) {
        return getChannelsByUserId(userUuid).size();
    }

    public static void addChannelUser(String userUuid, Channel channel) {
        CHANNEL_USER.put(channel, userUuid);
    }

    public static void removeChannelUser(Channel channel) {
        CHANNEL_USER.remove(channel);
    }

    public static String getUserByChannel(Channel channel) {
        return CHANNEL_USER.get(channel);
    }

}
