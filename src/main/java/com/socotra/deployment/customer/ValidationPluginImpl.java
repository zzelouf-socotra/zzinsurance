package com.socotra.deployment.customer;

import com.socotra.coremodel.ValidationItem;

import java.util.ArrayList;
import java.util.List;

public class ValidationPluginImpl implements ValidationPlugin {

    @Override
    public ValidationItem validate(ValidationPlugin.PersonalAutoQuoteRequest request) {
        PersonalAutoQuote quote = request.quote();
        List<String> errors = new ArrayList<>();

        for (VehicleQuote vehicle : quote.vehicles()) {
            String make = vehicle.data().make();
            String state = vehicle.data().state();

            if ("Tesla".equalsIgnoreCase(make) && "Pennsylvania".equalsIgnoreCase(state)) {
                String id = vehicle.data().licensePlate() != null
                        ? vehicle.data().licensePlate()
                        : vehicle.locator().toString();
                errors.add("Vehicle " + id + ": Tesla vehicles are not eligible for coverage in Pennsylvania");
            }
        }

        ValidationItem.ValidationItemBuilder builder = ValidationItem.builder()
                .locator(quote.locator())
                .elementType(quote.type());

        for (String error : errors) {
            builder.addError(error);
        }

        return builder.build();
    }
}
