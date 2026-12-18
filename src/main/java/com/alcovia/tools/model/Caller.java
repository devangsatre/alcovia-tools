package com.alcovia.tools.model;

/** An authenticated caller: the person (or the app acting for that person) making a tool call. */
public record Caller(String id, Role role) {
}
