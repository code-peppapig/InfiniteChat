package com.itpeppapig.infinitechat.contactservice.data.Balance;

import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;

@Data
@Accessors(chain = true)
public class BalanceResponse {

    private String userId;

    private BigDecimal balance;
}
