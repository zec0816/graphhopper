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

package com.graphhopper.gtfs.fare;

import com.conveyal.gtfs.GTFSFeed;
import com.graphhopper.gtfs.GtfsHelper;
import com.graphhopper.gtfs.GtfsStorage;

import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

public class FareCalculator {

    private final GtfsStorage gtfsStorage;

    public FareCalculator(GtfsStorage gtfsStorage) {
        this.gtfsStorage = gtfsStorage;
    }

    public Optional<Amount> cheapestFare(List<com.graphhopper.Trip.Leg> legs) {
        return legs.stream()
                .filter(leg -> leg instanceof com.graphhopper.Trip.PtLeg)
                .map(leg -> (com.graphhopper.Trip.PtLeg) leg)
                .findFirst().flatMap(firstPtLeg -> {
                    com.graphhopper.gtfs.fare.Trip faresTrip = new com.graphhopper.gtfs.fare.Trip();
                    Date firstPtDeparture = firstPtLeg.getDepartureTime();
                    legs.stream()
                            .filter(leg -> leg instanceof com.graphhopper.Trip.PtLeg)
                            .map(leg -> (com.graphhopper.Trip.PtLeg) leg)
                            .map(ptLeg -> {
                                final GTFSFeed gtfsFeed = gtfsStorage.getGtfsFeeds().get(ptLeg.feed_id);
                                return new com.graphhopper.gtfs.fare.Trip.Segment(ptLeg.feed_id, ptLeg.route_id,
                                        GtfsHelper.secondsBetween(firstPtDeparture, ptLeg.getDepartureTime()),
                                        gtfsFeed.stops.get(ptLeg.stops.get(0).stop_id).zone_id, gtfsFeed.stops.get(ptLeg.stops.get(ptLeg.stops.size() - 1).stop_id).zone_id,
                                        ptLeg.stops.stream().map(s -> gtfsFeed.stops.get(s.stop_id).zone_id).collect(Collectors.toSet()));
                            })
                            .forEach(faresTrip.segments::add);
                    return Fares.cheapestFare(gtfsStorage.getFares(), faresTrip);
                });
    }
}
