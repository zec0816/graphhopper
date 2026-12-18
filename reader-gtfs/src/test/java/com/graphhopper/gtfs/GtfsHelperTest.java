/*
 *  Licensed to GraphHopper GmbH under one or more contributor
 *  license agreements. See the NOTICE file distributed with this work for
 *  additional information regarding copyright ownership.
 *
 *  GraphHopper GmbH licenses this file to you under the Apache License,
 *  Version 2.0 (the "License"); you may not use this file except in
 *  compliance with the License. You may obtain a copy of the License at
 *
 *       http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 */
package com.graphhopper.gtfs;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.TimeZone;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GtfsHelperTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Kuala_Lumpur");

    private static Date at(int year, int month, int day, int hour, int minute) {
        return Date.from(LocalDateTime.of(year, month, day, hour, minute).atZone(ZONE).toInstant());
    }

    @Test
    void secondsBetweenAcrossMidnightInLastWeekOfYear() {
        // 26 Dec 23:40 -> 27 Dec 00:10. With the old "YYYY" (week-based year) pattern
        // 27 Dec 2026 was read as 27 Dec 2027, so the gap came out as a whole year.
        assertEquals(1800, GtfsHelper.secondsBetween(at(2026, 12, 26, 23, 40), at(2026, 12, 27, 0, 10)));
    }

    @ParameterizedTest(name = "Server time zone: {0}")
    @ValueSource(strings = {"UTC", "Asia/Kuala_Lumpur", "America/Los_Angeles", "Europe/Berlin"})
    @ResourceLock(Resources.TIME_ZONE)
    void secondsBetweenIsIndependentOfServerTimeZone(String serverZone) {
        Date from = at(2026, 12, 26, 23, 40);
        Date to = at(2026, 12, 27, 0, 10);

        TimeZone original = TimeZone.getDefault();
        try {
            TimeZone.setDefault(TimeZone.getTimeZone(ZoneId.of(serverZone)));
            assertEquals(1800L, GtfsHelper.secondsBetween(from, to));
        } finally {
            TimeZone.setDefault(original);
        }
    }

    @Test
    void secondsBetweenAcrossNewYear() {
        // 31 Dec 23:40 -> 1 Jan 01:20
        assertEquals(6000, GtfsHelper.secondsBetween(at(2026, 12, 31, 23, 40), at(2027, 1, 1, 1, 20)));
    }

    @Test
    @ResourceLock(Resources.TIME_ZONE)
    void secondsBetweenAcrossSpringForwardInLosAngeles() {
        ZoneId losAngeles = ZoneId.of("America/Los_Angeles");
        LocalDate day = LocalDate.of(2027, 3, 14);
        Date from = Date.from(day.atTime(1, 50).atZone(losAngeles).toInstant());
        Date to = Date.from(day.atTime(3, 10).atZone(losAngeles).toInstant());

        // Use the transition zone so a calculation in server-local time would count 80 minutes.
        TimeZone original = TimeZone.getDefault();
        try {
            TimeZone.setDefault(TimeZone.getTimeZone(losAngeles));
            assertEquals(1200, GtfsHelper.secondsBetween(from, to));
        } finally {
            TimeZone.setDefault(original);
        }
    }

    @Test
    void secondsBetweenOnOrdinaryDay() {
        // 15 Jun 10:00 -> 10:45
        assertEquals(2700, GtfsHelper.secondsBetween(at(2026, 6, 15, 10, 0), at(2026, 6, 15, 10, 45)));
    }
}
