package com.itpeppapig.infinitechat.offlinedatastoreservice.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.itpeppapig.infinitechat.offlinedatastoreservice.data.offlineMessage.OfflineMessageRequest;
import com.itpeppapig.infinitechat.offlinedatastoreservice.data.offlineMessage.OfflineMessageResponse;
import com.itpeppapig.infinitechat.offlinedatastoreservice.model.Message;


public interface MessageService extends IService<Message> {

    OfflineMessageResponse getOfflineMessage(OfflineMessageRequest request);

    void saveOfflineMessage(String message);
}
