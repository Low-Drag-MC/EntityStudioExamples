package com.lowdragmc.esexamples.vehicle.client.anim;

import com.lowdragmc.entitystudio.gui.editor.animgraph.AnimGraph;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.RowListConfigurator;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.RowListOption;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.SkeletalControlEditorNode;
import com.lowdragmc.esexamples.vehicle.anim.WheelBone;
import com.lowdragmc.esexamples.vehicle.anim.WheelControllerNode;
import com.lowdragmc.lowdraglib2.configurator.IConfigurable;
import com.lowdragmc.lowdraglib2.configurator.ui.Configurator;
import com.lowdragmc.lowdraglib2.gui.ui.data.Tooltips;
import com.lowdragmc.lowdraglib2.nodegraphtookit.api.node.NodeAttribute;
import com.lowdragmc.lowdraglib2.nodegraphtookit.api.type.TypeHandles;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.definition.IOptionDefinitionContext;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;

/**
 * The Wheel Controller in the Animation Blueprint editor: the list of wheels in a category of its own, and the stage
 * coach effect's three numbers. What runs is {@link WheelControllerNode}, registered under the same id.
 */
@NodeAttribute(
        name = "es_examples_vehicle.node.wheel_controller",
        group = "pose/skeletal_control",
        graphTypes = AnimGraph.class)
public class WheelControllerEditorNode extends SkeletalControlEditorNode {

    public static final String WHEELS_CATEGORY = "es_examples_vehicle.wheel_controller.category.wheels";
    private static final String WHEELS_CATEGORY_OPTION = "wheelsCategory";

    private final RowListOption<WheelBone> wheelRows =
            new RowListOption<>(this, WheelControllerNode.WHEELS, WheelBone::parse, WheelBone::write);

    @Override
    public String irTypeId() {
        return WheelControllerNode.TYPE;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("es_examples_vehicle.node.wheel_controller");
    }

    @Override
    protected void defineOwnOptions(IOptionDefinitionContext context) {
        context.addOption(WheelControllerNode.WHEELS, TypeHandles.STRING)
                .withDisplayName(Component.translatable("es_examples_vehicle.wheel_controller.wheels"))
                .withDefaultValue("")
                .showInInspectorOnly()
                .withoutConfigurator()
                .build();
        context.addOption(WheelControllerNode.SPOKES, TypeHandles.INT)
                .withDisplayName(Component.translatable("es_examples_vehicle.wheel_controller.spokes"))
                .withTooltips(Tooltips.of("es_examples_vehicle.wheel_controller.spokes.tips"))
                .withDefaultValue(0)
                .showInInspectorOnly()
                .build();
        context.addOption(WheelControllerNode.MAX_SPOKE_SPEED, TypeHandles.FLOAT)
                .withDisplayName(Component.translatable("es_examples_vehicle.wheel_controller.max_spoke_speed"))
                .withTooltips(Tooltips.of("es_examples_vehicle.wheel_controller.max_spoke_speed.tips"))
                .withDefaultValue(WheelControllerNode.DEFAULT_MAX_SPOKE_SPEED)
                .showInInspectorOnly()
                .build();
        context.addOption(WheelControllerNode.SHUTTER_SPEED, TypeHandles.FLOAT)
                .withDisplayName(Component.translatable("es_examples_vehicle.wheel_controller.shutter_speed"))
                .withTooltips(Tooltips.of("es_examples_vehicle.wheel_controller.shutter_speed.tips"))
                .withDefaultValue(WheelControllerNode.DEFAULT_SHUTTER_SPEED)
                .showInInspectorOnly()
                .build();
    }

    @Override
    protected void defineOwnCategories(IOptionDefinitionContext context) {
        category(context, WHEELS_CATEGORY_OPTION, WHEELS_CATEGORY, () -> new RowListConfigurator<>(
                WHEELS_CATEGORY,
                this::wheels,
                this::setWheels,
                WheelBone::new,
                WheelBone.class,
                "es_examples_vehicle.wheel_controller.row",
                row -> row.bone.name(),
                this::previewSkeleton,
                "es_examples_wheel_controller_wheel"));
    }

    /** A category of the Inspector: an option holding no value, drawn as the group it names, as ES's own nodes do. */
    private static void category(
            IOptionDefinitionContext context, String optionId, String label, Supplier<Configurator> content) {
        context.addOption(optionId, TypeHandles.STRING)
                .withDisplayName(Component.translatable(label))
                .withTooltips(Tooltips.of(label + ".tips"))
                .withDefaultValue("")
                .withoutSerialization()
                .withConfigurable((value, type) -> IConfigurable.create(group -> group.addConfigurator(content.get())))
                .showInInspectorOnly()
                .build();
    }

    @Override
    public boolean isUnpinnableTableOption(String optionId) {
        return WHEELS_CATEGORY_OPTION.equals(optionId) || super.isUnpinnableTableOption(optionId);
    }

    @Override
    protected List<String> ownExportedOptions() {
        return List.of(
                WheelControllerNode.WHEELS,
                WheelControllerNode.SPOKES,
                WheelControllerNode.MAX_SPOKE_SPEED,
                WheelControllerNode.SHUTTER_SPEED);
    }

    public List<WheelBone> wheels() {
        return wheelRows.get();
    }

    public void setWheels(List<WheelBone> wheels) {
        wheelRows.set(wheels);
    }

    @Override
    public List<BoneRef> boneReferences() {
        List<BoneRef> refs = new ArrayList<>();
        for (WheelBone row : wheels()) {
            refs.add(new BoneRef(WheelControllerNode.WHEELS, "es_examples_vehicle.wheel_controller.bone", row.bone.name()));
        }
        return refs;
    }
}
