package com.itpeppapig.infinitechat.contactservice.data.FriendList;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.List;

@Data
@Accessors(chain = true)
public class FriendListResponse {

    private long total;

    private List<FriendItem> list;
}
