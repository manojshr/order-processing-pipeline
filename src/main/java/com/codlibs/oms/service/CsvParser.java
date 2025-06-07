package com.codlibs.oms.service;

import com.opencsv.bean.CsvToBean;
import com.opencsv.bean.CsvToBeanBuilder;

import java.io.BufferedReader;
import java.util.Iterator;

public class CsvParser {

    public <T> Iterator<T> csvToBeanIterator(BufferedReader reader, Class<T> tClass) {
        CsvToBean<T> csvToBean = new CsvToBeanBuilder<T>(reader)
                .withType(tClass)
                .withIgnoreLeadingWhiteSpace(true)
                .build();
        return csvToBean.iterator();
    }
}
