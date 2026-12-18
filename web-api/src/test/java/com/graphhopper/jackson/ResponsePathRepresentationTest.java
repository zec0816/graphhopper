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
package com.graphhopper.jackson;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.graphhopper.GHResponse;
import com.graphhopper.ResponsePath;
import com.graphhopper.util.Helper;
import com.graphhopper.util.PointList;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * @author Peter Karich
 */
public class ResponsePathRepresentationTest {
    @Test
    public void testDecode() {
        PointList list = ResponsePathDeserializerHelper.decodePolyline("_p~iF~ps|U", 1, false, 1e5);
        assertEquals(Helper.createPointList(38.5, -120.2), list);

        list = ResponsePathDeserializerHelper.decodePolyline("_p~iF~ps|U_ulLnnqC_mqNvxq`@", 3, false, 1e5);
        assertEquals(Helper.createPointList(38.5, -120.2, 40.7, -120.95, 43.252, -126.453), list);
    }

    @Test
    public void testEncode() {
        PointList poly1 = Helper.createPointList(38.5, -120.2);
        assertEquals("_p~iF~ps|U", ResponsePathSerializer.encodePolyline(poly1, poly1.is3D(), 1e5));

        PointList poly = Helper.createPointList(38.5, -120.2, 40.7, -120.95, 43.252, -126.453);
        assertEquals("_p~iF~ps|U_ulLnnqC_mqNvxq`@", ResponsePathSerializer.encodePolyline(poly, poly.is3D(), 1e5));
    }

    @Test
    public void testBoth() {
        PointList list = Helper.createPointList(38.5, -120.2, 43.252, -126.453,
                40.7, -120.95, 50.3139, 10.61279, 50.04303, 9.49768);
        String str = ResponsePathSerializer.encodePolyline(list, list.is3D(), 1e5);
        assertEquals(list, ResponsePathDeserializerHelper.decodePolyline(str, list.size(), false, 1e5));

        list = Helper.createPointList(38.5, -120.2, 43.252, -126.453,
                40.7, -120.95, 40.70001, -120.95001);
        str = ResponsePathSerializer.encodePolyline(list, list.is3D(), 1e5);
        assertEquals(list, ResponsePathDeserializerHelper.decodePolyline(str, list.size(), false, 1e5));
    }

    @Test
    public void testDecode3D() {
        PointList list = ResponsePathDeserializerHelper.decodePolyline("_p~iF~ps|Uo}@", 1, true, 1e5);
        assertEquals(Helper.createPointList3D(38.5, -120.2, 10), list);

        list = ResponsePathDeserializerHelper.decodePolyline("_p~iF~ps|Uo}@_ulLnnqC_anF_mqNvxq`@?", 3, true, 1e5);
        assertEquals(Helper.createPointList3D(38.5, -120.2, 10, 40.7, -120.95, 1234, 43.252, -126.453, 1234), list);
    }

    @Test
    public void testEncode3D() {
        PointList poly1 = Helper.createPointList3D(38.5, -120.2, 10);
        assertEquals("_p~iF~ps|Uo}@", ResponsePathSerializer.encodePolyline(poly1, poly1.is3D(), 1e5));
        PointList poly = Helper.createPointList3D(38.5, -120.2, 10, 40.7, -120.95, 1234, 43.252, -126.453, 1234);
        assertEquals("_p~iF~ps|Uo}@_ulLnnqC_anF_mqNvxq`@?", ResponsePathSerializer.encodePolyline(poly, poly.is3D(), 1e5));
    }

    @Test
    public void testEncode1e6() {
        assertEquals("ohdfzAgt}bVoEL", ResponsePathSerializer.encodePolyline(Helper.createPointList(47.827608, 12.123476, 47.827712, 12.123469), false, 1e6));
    }

    @Test
    public void testFareWithCurrency() {
        GHResponse response = createResponse(new BigDecimal("2.50"), "USD");
        ObjectNode json = ResponsePathSerializer.jsonObject(response,
                new ResponsePathSerializer.Info(List.of(), 0, null),
                false, false, false, false, 1);
        ObjectNode path = (ObjectNode) json.at("/paths/0");
        assertEquals("US$ 2.50", path.get("fare").textValue().replace('\u00A0', ' '));
        assertEquals("USD", path.get("fare_currency").textValue());
    }

    @Test
    public void testFareWithoutCurrency() {
        GHResponse response = createResponse(new BigDecimal("2.50"), null);
        ObjectNode json = ResponsePathSerializer.jsonObject(response,
                new ResponsePathSerializer.Info(List.of(), 0, null),
                false, false, false, false, 1);
        ObjectNode path = (ObjectNode) json.at("/paths/0");
        assertEquals("¤ 2.50", path.get("fare").textValue().replace('\u00A0', ' '));
    }

    @Test
    public void testFareWithInvalidCurrency() {
        GHResponse response = createResponse(new BigDecimal("2.50"), "XYZ1");
        assertDoesNotThrow(() -> ResponsePathSerializer.jsonObject(response,
                new ResponsePathSerializer.Info(List.of(), 0, null),
                false, false, false, false, 1));
        ObjectNode json = ResponsePathSerializer.jsonObject(response,
                new ResponsePathSerializer.Info(List.of(), 0, null),
                false, false, false, false, 1);
        assertEquals("XYZ1", json.at("/paths/0/fare_currency").textValue());
    }

    private static GHResponse createResponse(BigDecimal fare, String currency) {
        ResponsePath path = new ResponsePath();
        path.setFare(fare);
        path.setFareCurrency(currency);
        GHResponse response = new GHResponse();
        response.add(path);
        return response;
    }
}
