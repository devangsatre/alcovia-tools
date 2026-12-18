package com.alcovia.tools.dto.args;

/**
 * Arguments of {@code list_students}: an optional name filter. The sample call passes an empty
 * object, so the name is absent by default.
 */
public record ListStudentsArgs(String name) {
}
