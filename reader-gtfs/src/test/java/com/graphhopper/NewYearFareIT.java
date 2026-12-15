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

package com.graphhopper;

import com.graphhopper.gtfs.GHStationLocation;
import com.graphhopper.gtfs.GraphHopperGtfs;
import com.graphhopper.gtfs.PtRouter;
import com.graphhopper.gtfs.PtRouterImpl;
import com.graphhopper.gtfs.Request;
import com.graphhopper.routing.TestProfiles;
import com.graphhopper.util.Helper;
import com.graphhopper.util.TranslationMap;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.TimeZone;

import static org.junit.jupiter.api.Assertions.*;

class NewYearFareIT {
    private static final String GRAPH_LOCATION = "target/NewYearFareIT";
    private static final ZoneId ZONE = ZoneId.of("Asia/Kuala_Lumpur");
    private static TimeZone originalTimeZone;
    private static GraphHopperGtfs graphHopper;
    private static PtRouter router;

    @BeforeAll
    static void init() {
        originalTimeZone = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone(ZONE));
        Helper.removeDir(new File(GRAPH_LOCATION));
        GraphHopperConfig config = new GraphHopperConfig();
        config.putObject("graph.location", GRAPH_LOCATION);
        config.putObject("gtfs.file", "files/newyear-feed");
        config.putObject("import.osm.ignored_highways", "");
        config.putObject("graph.encoded_values", "foot_access, foot_priority, foot_average_speed, car_access, car_average_speed");
        config.setProfiles(List.of(TestProfiles.accessSpeedAndPriority("foot"), TestProfiles.accessAndSpeed("car")));
        graphHopper = new GraphHopperGtfs(config);
        graphHopper.init(config);
        graphHopper.importOrLoad();
        router = new PtRouterImpl.Factory(config, new TranslationMap().doImport(), graphHopper.getBaseGraph(),
                graphHopper.getEncodingManager(), graphHopper.getLocationIndex(), graphHopper.getGtfsStorage())
                .createWithoutRealtimeFeed();
    }

    @AfterAll
    static void close() {
        try {
            if (graphHopper != null)
                graphHopper.close();
        } finally {
            TimeZone.setDefault(originalTimeZone);
        }
    }

    @Test
    void dec20TransferCostsOneTicket() {
        assertNightFare(LocalDate.of(2026, 12, 20), "N2", 200);
    }

    @Test
    @Disabled("CR-fare: enable after fix")
    void dec26TransferCostsOneTicket() {
        assertNightFare(LocalDate.of(2026, 12, 26), "N2", 200);
    }

    @Test
    @Disabled("CR-fare: enable after fix")
    void dec31LateTransferCostsTwoTickets() {
        assertNightFare(LocalDate.of(2026, 12, 31), "N3", 400);
    }

    private static void assertNightFare(LocalDate date, String secondTrip, int expectedCents) {
        Request request = new Request(List.of(new GHStationLocation("STAGECOACH"), new GHStationLocation("BULLFROG")),
                date.atTime(23, 30).atZone(ZONE).toInstant());
        GHResponse response = router.route(request);
        assertFalse(response.hasErrors(), response::toString);
        assertFalse(response.getAll().isEmpty(), "Expected a route on " + date);
        ResponsePath path = response.getBest();
        List<String> trips = path.getLegs().stream()
                .filter(Trip.PtLeg.class::isInstance)
                .map(leg -> ((Trip.PtLeg) leg).trip_id)
                .toList();
        assertEquals(List.of("N1", secondTrip), trips, "Transit trips on " + date);
        assertNotNull(path.getFare(), "Expected a fare on " + date);
        assertEquals(expectedCents, path.getFare().movePointRight(2).intValueExact(), "Fare in cents on " + date);
    }
}
