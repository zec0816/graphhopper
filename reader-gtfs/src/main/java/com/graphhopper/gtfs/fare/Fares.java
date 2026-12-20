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

import com.conveyal.gtfs.model.Fare;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

class Fares {
    static Optional<Amount> cheapestFare(Map<String, Map<String, Fare>> fares, Trip trip) {
        return ticketsBruteForce(fares, trip)
                .flatMap(tickets -> tickets.stream()
                        .map(ticket -> {
                            Fare fare = fares.get(ticket.feed_id).get(ticket.getFare().fare_id);
                            final BigDecimal priceOfOneTicket = BigDecimal.valueOf(fare.fare_attribute.price);
                            return new Amount(priceOfOneTicket, fare.fare_attribute.currency_type);
                        })
                        .collect(Collectors.groupingBy(Amount::getCurrencyType, Collectors.mapping(Amount::getAmount, Collectors.reducing(BigDecimal.ZERO, BigDecimal::add))))
                        .entrySet()
                        .stream()
                        .findFirst() // TODO: Tickets in different currencies for one trip
                        .map(e -> new Amount(e.getValue(), e.getKey())));
    }

    static Optional<List<Ticket>> ticketsBruteForce(Map<String, Map<String, Fare>> fares, Trip trip) {
        // Recursively enumerate all packages of tickets with which the trip can be done.
        // Take the cheapest.
        TicketPurchaseScoreCalculator ticketPurchaseScoreCalculator = new TicketPurchaseScoreCalculator();
        return allShoppingCarts(fares, trip)
                .max(Comparator.comparingDouble(ticketPurchaseScoreCalculator::calculateScore))
                .map(TicketPurchase::getTickets);
    }

    static Stream<TicketPurchase> allShoppingCarts(Map<String, Map<String, Fare>> fares, Trip trip) {
        // Recursively enumerate all packages of tickets with which the trip can be done.
        List<Trip.Segment> segments = trip.segments;
        List<List<FareAssignment>> result = allFareAssignments(fares, segments);
        return result.stream().map(TicketPurchase::new);
    }

    private static List<List<FareAssignment>> allFareAssignments(Map<String, Map<String, Fare>> fares, List<Trip.Segment> segments) {
        // Recursively enumerate all possible ways of assigning trip segments to fares.
        if (segments.isEmpty()) {
            ArrayList<List<FareAssignment>> emptyList = new ArrayList<>();
            emptyList.add(Collections.emptyList());
            return emptyList;
        } else {
            List<List<FareAssignment>> result = new ArrayList<>();
            Trip.Segment segment = segments.get(0);
            List<List<FareAssignment>> tail = allFareAssignments(fares, segments.subList(1, segments.size()));
            Collection<Fare> possibleFares = FareRuleMatcher.possibleFares(fares.get(segment.feed_id), segment);
            for (Fare fare : possibleFares) {
                for (List<FareAssignment> tailFareAssignments : tail) {
                    ArrayList<FareAssignment> fairAssignments = new ArrayList<>(tailFareAssignments);
                    FareAssignment fareAssignment = new FareAssignment(segment);
                    fareAssignment.setFare(fare);
                    fairAssignments.add(0, fareAssignment);
                    result.add(fairAssignments);
                }
            }
            return result;
        }
    }

}
