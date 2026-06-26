package com.socotra.deployment.customer;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

public class PrecommitPluginImpl implements PreCommitPlugin {

    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String NHTSA_URL = "https://vpic.nhtsa.dot.gov/api/vehicles/decodevin/%s?format=json";

    @Override
    public PersonalAutoQuote preCommit(PreCommitPlugin.PersonalAutoQuoteRequest request) {
        PersonalAutoQuote quote = request.quote();

        return quote.toBuilder()
                .vehicles(quote.vehicles().stream().map(this::enrichVehicleFromVin).toList())
                .build();
    }

    private VehicleQuote enrichVehicleFromVin(VehicleQuote vehicle) {
        VehicleQuote.VehicleQuoteData data = vehicle.data();
        String vin = data.vin();

        if (vin == null || vin.isBlank()) {
            return vehicle;
        }

        if (data.make() != null && data.model() != null && data.year() != null) {
            return vehicle;
        }

        VinResult result = fetchVinData(vin.trim().toUpperCase());
        if (result == null) {
            return vehicle;
        }

        return vehicle.toBuilder()
                .data(data.toBuilder()
                        .make(result.make != null ? result.make : data.make())
                        .model(result.model != null ? result.model : data.model())
                        .year(result.year != null ? result.year : data.year())
                        .build())
                .build();
    }

    private VinResult fetchVinData(String vin) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(String.format(NHTSA_URL, vin)))
                    .timeout(Duration.ofSeconds(5))
                    .GET()
                    .build();

            HttpResponse<String> response = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                return null;
            }

            JsonNode results = MAPPER.readTree(response.body()).get("Results");
            if (results == null || !results.isArray()) {
                return null;
            }

            String make = null, model = null, year = null;
            for (JsonNode item : results) {
                String value = item.path("Value").asText(null);
                if (value == null || value.isBlank() || value.equals("null") || value.equals("0")) {
                    continue;
                }
                switch (item.path("Variable").asText()) {
                    case "Make"       -> make  = value;
                    case "Model"      -> model = value;
                    case "Model Year" -> year  = value;
                }
            }

            return (make == null && model == null && year == null) ? null : new VinResult(make, model, year);

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        } catch (Exception e) {
            return null;
        }
    }

    private record VinResult(String make, String model, String year) {}
}
