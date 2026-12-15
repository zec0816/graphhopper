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

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;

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

    @Test
    void secondsBetweenAcrossNewYear() {
        // 31 Dec 23:40 -> 1 Jan 01:20
        assertEquals(6000, GtfsHelper.secondsBetween(at(2026, 12, 31, 23, 40), at(2027, 1, 1, 1, 20)));
    }

    @Test
    void secondsBetweenOnOrdinaryDay() {
        // 15 Jun 10:00 -> 10:45
        assertEquals(2700, GtfsHelper.secondsBetween(at(2026, 6, 15, 10, 0), at(2026, 6, 15, 10, 45)));
    }
}
