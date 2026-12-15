package com.itpeppapig.infinitechat.offlinedatastoreservice.data.offlineMessage;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

@Data
public class OfflineMessage implements Serializable {
    private Long total;

    private String sessionId;

    private String sessionName;

    private String sessionAvatar;

    private Integer sessionType;

    // 单聊会话的对端用户信息。前端会话列表是用对方 userId 作 key 的，
    // 不给出对端 id 的话，前端没法把这个会话对应到某个联系人身上
    private String peerUserId;

    private String peerUserName;

    private String peerUserAvatar;

    private List<OfflineMessageDetail> offlineMessageDetails;
}
