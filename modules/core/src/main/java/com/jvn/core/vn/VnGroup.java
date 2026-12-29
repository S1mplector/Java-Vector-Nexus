package com.jvn.core.vn;

/**
 * A group declared in a script. It belongs to the scenario's declarations; which characters are in which group
 * while the story runs is kept in {@link VnState#getDynamicGroups}.
 *
 * @param id identifier of the group
 * @param parentId group that contains it; may be {@code null}
 */
public record VnGroup(String id, String parentId) {}
