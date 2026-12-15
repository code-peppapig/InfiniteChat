package com.itpeppapig.infinitechat.messageingservice.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.itpeppapig.infinitechat.messageingservice.data.getRedPacket.RedPacketResponse;
import com.itpeppapig.infinitechat.messageingservice.data.receiveRedPackage.RedPacketUser;
import com.itpeppapig.infinitechat.messageingservice.mapper.RedPacketMapper;
import com.itpeppapig.infinitechat.messageingservice.model.RedPacket;
import com.itpeppapig.infinitechat.messageingservice.common.ServiceException;
import com.itpeppapig.infinitechat.messageingservice.mapper.RedPacketReceiveMapper;
import com.itpeppapig.infinitechat.messageingservice.mapper.UserMapper;
import com.itpeppapig.infinitechat.messageingservice.model.RedPacketReceive;
import com.itpeppapig.infinitechat.messageingservice.model.User;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class GetRedPacketService extends ServiceImpl<RedPacketMapper, RedPacket> {

    @Autowired
    private RedPacketReceiveMapper redPacketReceiveMapper;

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private UserService userService;

    /**
     * 获取红包详细信息，包括领取记录
     *
     * @param redPacketId 红包ID
     * @param currentUserId 当前登录用户，用来判断「我领过没有」；可为 null
     * @param pageNum     页码
     * @param pageSize    每页大小
     * @return 红包详情响应
     */
    public RedPacketResponse getRedPacketDetails(Long redPacketId, Long currentUserId, Integer pageNum, Integer pageSize) {
        RedPacket redPacket = this.getById(redPacketId);
        if (redPacket == null) {
            throw new ServiceException("红包不存在");
        }

        List<RedPacketReceive> receives = redPacketReceiveMapper.selectByRedPacketId(redPacketId, (pageNum - 1) * pageSize, pageSize);
        List<RedPacketUser> userList = convertToUserList(receives);

        User sender = userService.getById(redPacket.getSenderId());

        RedPacketResponse response = new RedPacketResponse()
                .setList(userList)
                .setSenderName(sender == null ? null : sender.getUserName())
                .setSenderAvatar(sender == null ? null : sender.getAvatar())
                .setRedPacketWrapperText(redPacket.getRedPacketWrapperText())
                .setRedPacketType(redPacket.getRedPacketType())
                .setTotalAmount(redPacket.getTotalAmount())
                .setTotalCount(redPacket.getTotalCount())
                .setRemainingAmount(redPacket.getRemainingAmount())
                .setRemainingCount(redPacket.getRemainingCount())
                .setStatus(redPacket.getStatus());

        // 关键：把「我领过没、领了多少」一并返回。
        // 前端原来只能靠本地消息上的标记，刷新或换设备就没了，红包能反复点开。
        if (currentUserId != null) {
            QueryWrapper<RedPacketReceive> wrapper = new QueryWrapper<>();
            wrapper.eq("red_packet_id", redPacketId).eq("receiver_id", currentUserId);
            RedPacketReceive mine = redPacketReceiveMapper.selectOne(wrapper);
            response.setMyReceived(mine != null);
            response.setMyReceivedAmount(mine == null ? null : mine.getAmount());
        } else {
            response.setMyReceived(false);
        }

        return response;
    }

    /**
     * 将领取记录转换为用户列表
     *
     * @param receives 领取记录
     * @return 用户列表
     */
    private List<RedPacketUser> convertToUserList(List<RedPacketReceive> receives) {
        List<RedPacketUser> userList = new ArrayList<>();
        for (RedPacketReceive receive : receives) {
            User user = userMapper.selectById(receive.getReceiverId());
            userList.add(new RedPacketUser(
                    String.valueOf(receive.getReceiverId()),
                    user == null ? "已注销用户" : user.getUserName(),
                    user == null ? null : user.getAvatar(),
                    String.valueOf(receive.getReceivedAt()),
                    receive.getAmount()));
        }
        return userList;
    }
}
