package com.itpeppapig.infinitechat.offlinedatastoreservice.data.offlineMessage;

import lombok.Data;
import lombok.experimental.Accessors;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

@Data
@Accessors(chain = true)
public class OfflineMessageRequest {

    // userId 是 Long 类型，@NotEmpty 只适用于字符串和集合，用在这里会抛 HV000030
    @NotNull(message = "用户 ID 不能为空")
    private Long userId;

    @NotBlank(message = "时间不能为空")
    private String time;
}
