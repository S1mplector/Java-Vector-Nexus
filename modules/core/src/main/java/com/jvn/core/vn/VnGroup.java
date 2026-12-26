package com.jvn.core.vn;

/**
 * A group that moves its members together.
 *
 * @param id identifier of the group
 * @param parentId group that contains it, if any
 */
public record VnGroup(String id, String parentId) {}
