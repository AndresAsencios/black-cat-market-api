package org.yearup.models;

import java.math.BigDecimal;
import java.util.List;

public record OrderDetails(
        Order order,
        List<OrderLineItem> lineItems,
        BigDecimal total)
{
}