package com.codlibs.oms.service;

import com.codlibs.oms.dto.OrderIdCsvBean;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CsvParserTest {

    @Test
    void orderIdFileSkipsHeaderRow() {
        var reader = new BufferedReader(new StringReader("OrderId\norder-1\norder-2"));

        List<String> orderIds = new ArrayList<>();
        new CsvParser().csvToBeanIterator(reader, OrderIdCsvBean.class)
                .forEachRemaining(bean -> orderIds.add(bean.orderId()));

        assertThat(orderIds).containsExactly("order-1", "order-2");
    }
}
