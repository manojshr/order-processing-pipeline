package com.codlibs.oms.dto;

import com.opencsv.bean.CsvBindByName;

public class OrderIdCsvBean {
    @CsvBindByName(column = "OrderId")
    private String orderId;

    public String orderId() {
        return orderId;
    }
}
