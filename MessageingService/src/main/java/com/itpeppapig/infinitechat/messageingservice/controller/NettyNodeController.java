package com.itpeppapig.infinitechat.messageingservice.controller;

import com.itpeppapig.infinitechat.messageingservice.common.Result;
import com.itpeppapig.infinitechat.messageingservice.constants.UserConstants;
import com.itpeppapig.infinitechat.messageingservice.data.node.NettyNodeResponse;
import com.itpeppapig.infinitechat.messageingservice.model.NettyNode;
import com.itpeppapig.infinitechat.messageingservice.service.NettyNodeRouter;
import com.itpeppapig.infinitechat.messageingservice.util.ConsistentHash;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Netty 节点路由查询接口。
 *
 * <p>回答「某个用户应该落在哪台 Netty 节点上」：
 * 一致性哈希算出来的归属节点，与 Redis 里登记的实际在线节点，一起返回，方便对照排查。
 */
@RestController
@RequestMapping("/api/v1/chat/node")
@Slf4j
public class NettyNodeController {

    @Autowired
    private NettyNodeRouter nettyNodeRouter;

    @Autowired
    private RedisTemplate<String, String> redisTemplate;

    /**
     * 查单个用户的归属节点。
     */
    @GetMapping("/{userId}")
    public Result<NettyNodeResponse> locate(@PathVariable("userId") String userId) {
        NettyNodeResponse response = build(userId);

        return Result.OK(response);
    }

    /**
     * 批量查多个用户的归属节点，逗号分隔。
     */
    @GetMapping
    public Result<List<NettyNodeResponse>> locateBatch(@RequestParam("userIds") String userIds) {
        List<NettyNodeResponse> list = new ArrayList<>();
        if (userIds != null) {
            for (String raw : userIds.split(",")) {
                String uid = raw.trim();
                if (!uid.isEmpty()) {
                    list.add(build(uid));
                }
            }
        }

        return Result.OK(list);
    }

    private NettyNodeResponse build(String userId) {
        NettyNode hashNode = nettyNodeRouter.locate(userId);
        String onlineNode = redisTemplate.opsForValue().get(UserConstants.USER_SESSION + userId);

        List<NettyNode> nodes = nettyNodeRouter.nodes();
        List<String> addresses = nodes.stream().map(NettyNode::address).collect(Collectors.toList());

        NettyNodeResponse response = new NettyNodeResponse()
                .setUserId(userId)
                .setHashNode(hashNode == null ? null : hashNode.address())
                .setOnlineNode(onlineNode)
                .setOnline(onlineNode != null && !onlineNode.isEmpty())
                .setMatched(hashNode != null && onlineNode != null
                        && hashNode.getHost().equals(onlineNode))
                .setNodes(addresses)
                .setVirtualNodes(ConsistentHash.DEFAULT_VIRTUAL_NODES);

        return response;
    }
}
