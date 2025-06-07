package com.codlibs.oms.dto;

import com.opencsv.bean.CsvBindByPosition;

public class OrderIdCsvBean {
    @CsvBindByPosition(position = 0)
    private String orderId;

    public String orderId() {
        return orderId;
    }
}
