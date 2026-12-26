package com.lowdragmc.esexamples.ai_playground.band.dev;

import com.lowdragmc.entitystudio.gui.editor.importer.SourceModel;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.esexamples.ai_playground.band.CrowdRoom;
import com.lowdragmc.esexamples.ai_playground.band.CrowdRoom.Kind;
import com.lowdragmc.esexamples.ai_playground.band.CrowdRoom.Seat;
import com.lowdragmc.esexamples.ai_playground.band.StageRoom;
import java.util.Locale;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Makes what a client adds to the stage: the crowd, the strings with their notes, the night, and what is thrown. */
final class CrowdAssets {

    private final ESObject things;
    private final Materials materials;
    private final String skin;
    /** The same for what must be seen well: the notes and where one strikes them. */
    private final String note;

    private CrowdAssets(Materials materials) {
        this.materials = materials;
        SourceModel source = Files.imported("crowd");
        things = Files.instance(source, "crowd");
        skin = materials.baked("crowd");
        note = materials.baked("crowd", "note", 1.5f);
    }

    static void build(Materials materials) {
        CrowdAssets made = new CrowdAssets(materials);
        made.critters();
        made.strings();
        made.night();
        made.show();
    }

    /** One of the model's things by itself, in {@code material}. */
    private ESObject thing(String name, String as, String material) {
        ESObject thing = StageAssets.child(things, name).copyWithNewIds();
        thing.setName(as);
        for (MeshRendererBase mesh : Materials.meshes(thing)) {
            String[] slots = mesh.materials().clone();
            java.util.Arrays.fill(slots, material);
            mesh.setMaterials(slots);
        }
        return thing;
    }

    private void critters() {
        ESObject root = new ESObject("critters");
        int number = 0;
        for (Seat seat : CrowdRoom.SEATS) {
            Kind kind = seat.kind();
            ESObject one = new ESObject("critter" + number);
            one.transform().localPosition(seat.at());
            one.transform().localRotation(new Quaternionf().rotationY(seat.yaw()));
            one.transform().localScale(seat.size(), seat.size(), seat.size());
            ESObject body = thing(kind.name().toLowerCase(Locale.ROOT), "body", skin);
            one.addChild(body);
            for (int side : new int[] {1, -1}) {
                ESObject arm = new ESObject(side > 0 ? "armL" : "armR");
                arm.transform().localPosition(side * -kind.shoulder.x, kind.shoulder.y, kind.shoulder.z);
                arm.addChild(thing("arm", "arm", skin));
                if (seat.waves() && side < 0) {
                    ESObject wand = thing("wand", "wand", skin);
                    wand.transform().localPosition(0f, -0.25f, -0.02f);
                    wand.transform().localRotation(new Quaternionf().rotationX((float) Math.PI));
                    arm.addChild(wand);
                }
                one.addChild(arm);
            }
            root.addChild(one);
            if (seat.floats()) {
                ESObject pad = thing("pad", "pad" + number, skin);
                pad.transform().localPosition(seat.at().x, seat.at().y - 0.012f, seat.at().z);
                pad.transform().localRotation(new Quaternionf().rotationY(number * 2.4f));
                pad.transform().localScale(seat.size() * 1.12f, 1f, seat.size() * 1.12f);
                root.addChild(pad);
            }
            number++;
        }
        Files.prefab(StageRoom.CRITTERS, root);
    }

    private void strings() {
        ESObject root = new ESObject("strings");
        root.addChild(thing("strings", "road", materials.strings));
        for (int lane = 0; lane < 4; lane++) {
            ESObject target = thing("target", "target" + lane, note);
            target.transform().localPosition(StageRoom.string(lane, StageRoom.STRIKE, -0.02f));
            root.addChild(target);
        }
        pool(root, "bud", "bud", note, CrowdRoom.BUDS);
        pool(root, "bloom", "bloom", note, CrowdRoom.BLOOMS);
        pool(root, "tail", "tail", materials.tail, CrowdRoom.TAILS);
        Files.prefab(StageRoom.STRINGS, root);
    }

    private void pool(ESObject root, String thing, String as, String material, int count) {
        for (int i = 0; i < count; i++) {
            ESObject one = thing(thing, as + i, material);
            one.setVisible(false);
            root.addChild(one);
        }
    }

    private void night() {
        ESObject dome = thing("night", "dome", materials.night);
        Vector3f middle = StageRoom.POND;
        dome.transform().localPosition(middle.x, 0f, middle.z);
        dome.transform().localScale(StageRoom.POND_WIDE + 0.2f, 15.5f, StageRoom.POND_WIDE + 0.2f);
        ESObject root = new ESObject("night");
        root.addChild(dome);
        Files.prefab(StageRoom.NIGHT, root);
    }

    /** What comes with a show: the lamps' beams, the mirrored ball, and what is thrown at who plays badly or well. */
    private void show() {
        ESObject root = new ESObject("show");
        for (int i = 0; i < StageRoom.HEADS.size(); i++) {
            ESObject beam = thing("cone", "beam" + i, materials.beam);
            Vector3f at = StageRoom.HEADS.get(i);
            beam.transform().localPosition(at.x, at.y, at.z);
            root.addChild(beam);
        }
        ESObject ball = thing("mirrors", "mirrors", skin);
        ball.transform().localPosition(StageRoom.MIRRORS);
        ball.setVisible(false);
        root.addChild(ball);
        pool(root, "tomato", "tomato", skin, CrowdRoom.THROWN);
        pool(root, "rose", "rose", skin, CrowdRoom.THROWN);
        Files.prefab(StageRoom.SHOW, root);
    }
}
