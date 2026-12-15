package com.itpeppapig.infinitechat.momentservice.data.createMoment;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import lombok.experimental.Accessors;

import java.util.List;

@Data
@Accessors(chain = true)
public class CreateMomentResponse {
    @JsonSerialize(using = ToStringSerializer.class)
    private Long momentId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long userId;

    private String text;

    private List<String> mediaUrls;
}