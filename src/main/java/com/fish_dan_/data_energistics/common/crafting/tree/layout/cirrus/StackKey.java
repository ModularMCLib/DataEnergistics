package com.fish_dan_.data_energistics.common.crafting.tree.layout.cirrus;

/** An exact DE material identity plus its actual resource presentation type. */
public record StackKey(String canonicalKey, Namespace contentTypeId) {}
