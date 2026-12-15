package com.itpeppapig.infinitechat.offlinedatastoreservice.consumer;

import com.itpeppapig.infinitechat.offlinedatastoreservice.constants.kafka.KafkaConstants;
import com.itpeppapig.infinitechat.offlinedatastoreservice.service.MessageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class MessageConsumer {
    @Autowired
    private MessageService messageService;

    @KafkaListener(topics = KafkaConstants.topic, groupId = KafkaConstants.consumerGroupId)
    public void listen(String message){
        try {
            messageService.saveOfflineMessage(message);
        } catch (Exception e) {
            // 这里必须兜住异常、不再往外抛。
            // 抛出去的话 Kafka 会不断重试同一条坏消息，把整个分区卡住，
            // 后面所有消息都拉不到——为了个别坏消息拖垮整条链路不值当。
            log.error("处理离线消息失败，已跳过该消息: {}", e.getMessage(), e);
        }
    }
}