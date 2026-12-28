package io.github.piotr_janczukowicz.test.model;

import java.util.List;

public record TestItem(long id) {

    public record CloudItems(Integer size, Integer pagelen, String next, List<TestItem> values) {}

    public record DataCenterItems(
            Integer size,
            Integer limit,
            Boolean isLastPage,
            Integer start,
            Integer nextPageStart,
            List<TestItem> values) {}
}
