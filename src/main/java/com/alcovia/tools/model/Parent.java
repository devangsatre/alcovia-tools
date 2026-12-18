package com.alcovia.tools.model;

import java.util.List;

public record Parent(
        String parentId,
        String name,
        List<String> studentIds) {

    public Parent {
        studentIds = studentIds == null ? List.of() : List.copyOf(studentIds);
    }
}
