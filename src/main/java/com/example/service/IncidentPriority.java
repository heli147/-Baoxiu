package com.example.service;

import com.example.entity.WorkOrder.Priority;
import java.util.regex.Pattern;

final class IncidentPriority {
    private static final Pattern CRITICAL_WATER = Pattern.compile(
        "爆管|爆裂|爆开|水管.{0,5}破裂|大量.{0,4}漏水|持续喷水|往外喷|积水.{0,8}(走廊|插座|电源)|漏水.{0,8}(插座|电源)");
    private static final Pattern HAZARD = Pattern.compile("冒烟|烟雾|焦味|烧焦|火花|着火|触电|漏电|燃气味|燃气泄漏|水碰到.{0,6}(插座|电源)");
    private static final Pattern NEGATED_HAZARD = Pattern.compile(
        "(没发现|没有|未见|无)(冒烟|烟雾|焦味|烧焦|火花|触电|漏电|燃气味)");
    private static final Pattern URGENT_PLUMBING = Pattern.compile("持续漏水|马桶.{0,5}(堵塞|无法使用)|厕所.{0,5}(堵塞|无法使用)");

    private IncidentPriority() {}

    static boolean requiresImmediateResponse(String description) {
        String observations = NEGATED_HAZARD.matcher(description).replaceAll("");
        return CRITICAL_WATER.matcher(observations).find() || HAZARD.matcher(observations).find();
    }

    static Priority raise(Priority selected, String description) {
        if (requiresImmediateResponse(description)) return Priority.CRITICAL;
        if (selected == Priority.NORMAL && URGENT_PLUMBING.matcher(description).find()) return Priority.URGENT;
        return selected;
    }
}
