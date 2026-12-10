package com.lowdragmc.esexamples.vehicle.sim;

import com.lowdragmc.lowdraglib2.configurator.ConfiguratorParser;
import com.lowdragmc.lowdraglib2.configurator.ui.Configurator;
import com.lowdragmc.lowdraglib2.configurator.ui.ConfiguratorGroup;
import java.util.function.Supplier;

/**
 * The Inspector row of one element of a settings list (a wheel, a wing, a thruster): its own fields, edited in place.
 * The list's {@code @ConfigList} names a method that calls this, since the Inspector has no row of its own for a class
 * it does not know.
 */
public final class SetupRows {

    private SetupRows() {}

    public static Configurator row(String label, Supplier<?> element) {
        ConfiguratorGroup group = new ConfiguratorGroup(label, true);
        Object value = element.get();
        if (value != null) {
            ConfiguratorParser.createConfigurators(group, value);
        }
        return group;
    }
}
