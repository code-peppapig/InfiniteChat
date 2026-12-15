package com.itpeppapig.infinitechat.contactservice.data.ModifyApply;

import lombok.Data;
import lombok.experimental.Accessors;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import java.util.List;

@Data
@Accessors(chain = true)
public class ModifyApplyRequest {

    @NotNull(message = "发起者 uuid 不能为空")
    private Long userUuid;

    @NotNull(message = "状态不能为空")
    private Integer status;

    /**
     * 注意：集合/数组要用 @Size，@Length 只适用于 String，
     * 否则 Hibernate Validator 会抛 HV000030（No validator could be found for constraint 'Length'）。
     */
    @NotNull(message = "接收者列表不能为空")
    @Size(min = 1, max = 100, message = "接收者数量需在 1-100 之间")
    private List<Long> receiveUserUuids;
}
