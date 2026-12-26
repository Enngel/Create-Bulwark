package com.en001.bulwark.client.ponder;

import com.en001.bulwark.content.anchor.FieldAnchorBlockEntity;
import com.en001.bulwark.content.anchor.LinkState;
import com.en001.bulwark.content.energy.EmergencyRackBlockEntity;
import com.en001.bulwark.content.energy.MooringCouplerBlockEntity;
import com.en001.bulwark.content.module.LampModuleBlock;
import com.en001.bulwark.content.module.LampStatus;
import com.en001.bulwark.content.reactor.ReactorCasingBlock;
import com.en001.bulwark.content.reactor.ReactorCell;
import com.en001.bulwark.content.reactor.ReactorConsoleBlockEntity;
import com.en001.bulwark.content.reactor.ReactorCoreBlock;
import com.en001.bulwark.content.reactor.ReactorRules;
import com.en001.bulwark.content.reactor.ReactorState;
import com.en001.bulwark.content.reactor.ReactorStructure;
import com.en001.bulwark.content.sensor.ImpactSensorBlock;
import com.en001.bulwark.registry.AnchorRegistry;
import com.en001.bulwark.registry.BulwarkRegistry;
import com.en001.bulwark.registry.ReactorRegistry;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.WorldSectionElement;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import com.en001.bulwark.content.energy.WardPlateBlockEntity;
import com.en001.bulwark.content.service.ServiceMeterBlock;
import com.en001.bulwark.content.service.ServiceMeterBlockEntity;
import com.en001.bulwark.network.FieldReport;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

public final class BulwarkScenes {
    private BulwarkScenes() {
    }

    private static void start(SceneBuilder scene, String id, String title) {
        scene.title(id, title);
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(10);
    }

    private static void core(SceneBuilder scene, SceneBuildingUtil util) {
        scene.world().showSection(util.select().position(1, 1, 2), Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(util.select().position(2, 1, 2), Direction.DOWN);
        scene.idle(15);
    }

    private static void say(SceneBuilder scene, int ticks, String text, net.minecraft.world.phys.Vec3 at) {
        scene.overlay().showText(ticks).text(text).pointAt(at).placeNearTarget().attachKeyFrame();
        scene.idle(ticks + 10);
    }

    public static void assembly(SceneBuilder scene, SceneBuildingUtil util) {
        start(scene, "assembly", "Building a Bulwark shield");
        scene.world().showSection(util.select().position(1, 1, 2), Direction.DOWN);
        scene.idle(15);
        say(scene, 70, "A Bulwark Shield Generator is the core of every shield. The Small one is the first you can build", util.vector().topOf(1, 1, 2));
        scene.world().showSection(util.select().fromTo(2, 1, 2, 3, 1, 2), Direction.DOWN);
        scene.idle(15);
        say(scene, 70, "Place Field Bus next to the generator. Every Bulwark module that touches the bus joins the shield", util.vector().topOf(2, 1, 2));
        scene.world().showSection(util.select().position(3, 1, 1), Direction.DOWN);
        scene.idle(15);
        say(scene, 70, "Integrity Matrices give the field its integrity: the damage it can take before it collapses",
                util.vector().topOf(3, 1, 1));
        scene.world().showSection(util.select().position(3, 1, 3), Direction.DOWN);
        scene.idle(15);
        say(scene, 70, "Regenerator Coils make it recover faster after a hit, but they heat up", util.vector().topOf(3, 1, 3));
        scene.overlay().showOutline(PonderPalette.BLUE, "core", util.select().position(1, 1, 2), 80);
        say(scene, 80, "The field needs a steady flow of energy. Feed the generator FE from an alternator or a battery, or put furnace fuel in it",
                util.vector().blockSurface(util.grid().at(1, 1, 2), Direction.WEST));
        say(scene, 80, "Wear Engineer's Goggles and look at the generator: they show the shield's strength, the FE it needs and what is missing",
                util.vector().topOf(1, 1, 2));
        scene.markAsFinished();
    }

    public static void fieldDynamo(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        start(scene, "field_dynamo", "Making Pulse with a Field Dynamo");
        scene.world().showSection(util.select().fromTo(1, 1, 1, 2, 1, 1), Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(util.select().position(2, 1, 2), Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(util.select().fromTo(3, 1, 2, 4, 1, 2), Direction.DOWN);
        scene.idle(10);
        scene.world().setKineticSpeed(util.select().fromTo(2, 1, 2, 4, 1, 2), 32);
        scene.idle(10);
        say(scene, 70, "A Field Dynamo on the bus turns rotation into Pulse (FC)", util.vector().topOf(2, 1, 2));
        say(scene, 70, "It needs at least 32 RPM. Slower than that, or overstressed, it stops", util.vector().topOf(4, 1, 2));
        say(scene, 70, "Pulse pays for regeneration, outgoing shots and pushes. The faster it spins, the more FC it makes and the more stress it takes",
                util.vector().topOf(3, 1, 2));
        say(scene, 70, "Flywheel Capacitors on the bus store Pulse for bursts", util.vector().topOf(2, 1, 1));
        scene.markAsFinished();
    }

    public static void smallShieldGenerator(SceneBuilder scene, SceneBuildingUtil util) {
        start(scene, "small_shield_generator", "Building a Small Shield Generator");
        scene.world().showSection(util.select().position(2, 1, 2), Direction.DOWN);
        scene.idle(15);
        say(scene, 80, "The Small Shield Generator is the first generator class, built from brass, rose quartz and electron tubes",
                util.vector().topOf(2, 1, 2));
        scene.world().showSection(util.select().position(3, 1, 2), Direction.WEST);
        scene.idle(10);
        lever(scene, util, new BlockPos(3, 1, 2), new BlockPos(2, 1, 2));
        say(scene, 80, "A redstone signal switches it on. It runs a full field by itself: no modules needed",
                util.vector().blockSurface(util.grid().at(2, 1, 2), Direction.EAST));
        say(scene, 80, "It runs on FE from any cable, or on furnace fuel: right-click it with coal, or feed it with a funnel or a hopper",
                util.vector().blockSurface(util.grid().at(2, 1, 2), Direction.SOUTH));
        say(scene, 80, "Size (1 to 64 blocks) and strength (up to x3) are set at the Field Architect's Table. Modules on a Field Bus still add to it",
                util.vector().topOf(2, 1, 2));
        say(scene, 80, "When enough damage gets through, the field collapses: it is down for 3 seconds, then charges back up over 2 seconds",
                util.vector().topOf(2, 1, 2));
        scene.markAsFinished();
    }

    private static void lever(SceneBuilder scene, SceneBuildingUtil util, BlockPos lever, BlockPos on) {
        scene.world().toggleRedstonePower(util.select().position(lever));
        scene.effects().indicateRedstone(on);
        scene.idle(10);
    }

    public static void mediumShieldGenerator(SceneBuilder scene, SceneBuildingUtil util) {
        start(scene, "medium_shield_generator", "Upgrading to a Medium Shield Generator");
        scene.world().showSection(util.select().fromTo(2, 1, 2, 2, 2, 2), Direction.DOWN);
        scene.idle(15);
        say(scene, 80, "The Medium Shield Generator is crafted from the Small one. It is two blocks tall: the block above must be free",
                util.vector().topOf(2, 2, 2));
        scene.world().showSection(util.select().position(3, 2, 2), Direction.WEST);
        scene.idle(10);
        lever(scene, util, new BlockPos(3, 2, 2), new BlockPos(2, 2, 2));
        say(scene, 80, "Both blocks are the generator: redstone on either switches it on, and FE cables, funnels and goggles work on both",
                util.vector().blockSurface(util.grid().at(2, 2, 2), Direction.EAST));
        say(scene, 80, "Radius 8 to 96 blocks, strength up to x5 and up to 16 modules, set at the Field Architect's Table",
                util.vector().topOf(2, 2, 2));
        say(scene, 80, "Breaking either block drops the generator. After a collapse the field is down for 5 seconds, then charges back up",
                util.vector().topOf(2, 2, 2));
        scene.markAsFinished();
    }

    public static void bigShieldGenerator(SceneBuilder scene, SceneBuildingUtil util) {
        start(scene, "big_shield_generator", "Upgrading to a Big Shield Generator");
        scene.world().showSection(util.select().fromTo(1, 1, 1, 3, 2, 3), Direction.DOWN);
        scene.idle(15);
        say(scene, 80, "The Big Shield Generator is crafted from the Medium one. It fills 3 x 3 x 2 blocks around the spot you place it on",
                util.vector().topOf(2, 2, 2));
        scene.world().showSection(util.select().position(4, 1, 2), Direction.WEST);
        scene.idle(10);
        lever(scene, util, new BlockPos(4, 1, 2), new BlockPos(3, 1, 2));
        say(scene, 80, "Every block of it is the generator: redstone on any outer face switches it on, and FE cables, funnels and goggles work on all of them",
                util.vector().blockSurface(util.grid().at(3, 1, 2), Direction.EAST));
        say(scene, 80, "Radius 16 to 128 blocks, strength up to x8 and up to 24 modules. Big shells need a lot of FE",
                util.vector().topOf(2, 2, 2));
        say(scene, 80, "Breaking any block drops the generator. After a collapse the field is down for 8 seconds, then charges back up",
                util.vector().topOf(2, 2, 2));
        scene.markAsFinished();
    }

    public static void largeShieldGenerator(SceneBuilder scene, SceneBuildingUtil util) {
        start(scene, "large_shield_generator", "Upgrading to a Large Shield Generator");
        scene.world().showSection(util.select().fromTo(1, 1, 1, 3, 3, 3), Direction.DOWN);
        scene.idle(15);
        say(scene, 80, "The Large Shield Generator is crafted from the Big one. It fills 3 x 3 x 3 blocks: the block you aim at becomes its bottom layer",
                util.vector().topOf(2, 3, 2));
        scene.world().showSection(util.select().position(4, 1, 2), Direction.WEST);
        scene.idle(10);
        lever(scene, util, new BlockPos(4, 1, 2), new BlockPos(3, 1, 2));
        say(scene, 80, "Every block of it is the generator: redstone on any outer face switches it on, and FE cables, funnels and goggles work on all of them",
                util.vector().blockSurface(util.grid().at(3, 1, 2), Direction.EAST));
        say(scene, 80, "Radius 32 to 192 blocks, strength up to x12 and up to 40 modules. Its biggest fields need a power plant",
                util.vector().topOf(2, 3, 2));
        say(scene, 80, "Breaking any block drops the generator. After a collapse the field is down for 12 seconds, then charges back up",
                util.vector().topOf(2, 3, 2));
        scene.markAsFinished();
    }

    public static void giganticShieldGenerator(SceneBuilder scene, SceneBuildingUtil util) {
        start(scene, "gigantic_shield_generator", "Upgrading to a Gigantic Shield Generator");
        scene.world().showSection(util.select().fromTo(0, 1, 0, 4, 3, 4), Direction.DOWN);
        scene.idle(15);
        say(scene, 80, "The Gigantic Shield Generator is crafted from the Large one. It fills 5 x 5 x 3 blocks: the block you aim at becomes its bottom layer",
                util.vector().topOf(2, 3, 2));
        scene.world().showSection(util.select().position(2, 4, 4), Direction.DOWN);
        scene.idle(10);
        lever(scene, util, new BlockPos(2, 4, 4), new BlockPos(2, 3, 4));
        say(scene, 80, "Every block of it is the generator: redstone on any outer face switches it on, and FE cables, funnels and goggles work on all of them",
                util.vector().topOf(2, 3, 4));
        say(scene, 90, "Radius 48 to 256 blocks, strength up to x20 and up to 64 modules. A city-sized field at full strength needs a reactor-sized power plant",
                util.vector().topOf(2, 3, 2));
        say(scene, 80, "Breaking any block drops the generator. After a collapse the field is down for 20 seconds, then charges back up",
                util.vector().topOf(2, 3, 2));
        scene.markAsFinished();
    }

    public static void hullShieldGenerator(SceneBuilder scene, SceneBuildingUtil util) {
        start(scene, "hull_shield_generator", "Shielding a ship with a Hull Shield Generator");
        scene.world().showSection(util.select().position(3, 1, 2), Direction.DOWN);
        scene.idle(15);
        say(scene, 80, "The Hull Shield Generator is the branch for ships, built from sturdy sheets, brass and a precision mechanism",
                util.vector().topOf(3, 1, 2));
        say(scene, 80, "Hull Skin follows the outside of an assembled ship. Goggles show its size",
                util.vector().topOf(3, 1, 2));
        scene.world().showSection(util.select().fromTo(3, 1, 1, 3, 2, 1), Direction.DOWN);
        scene.idle(15);
        say(scene, 90, "Strength goes up to x20 with hull hardware: each Integrity Matrix on its bus carries 400 square metres of shield one step above x1",
                util.vector().topOf(3, 2, 1));
        say(scene, 80, "On the Hull generator those matrices take no module slot. A bigger ship needs more of them for the same strength",
                util.vector().topOf(3, 2, 1));
        scene.markAsFinished();
    }

    public static void shapeLens(SceneBuilder scene, SceneBuildingUtil util) {
        start(scene, "shape_lens", "Choosing the shield type with a Shape Lens");
        core(scene, util);
        scene.world().showSection(util.select().position(3, 1, 2), Direction.DOWN);
        scene.idle(15);
        say(scene, 70, "Use a Shape Lens on the bus to choose Dome, Bubble or Hull Skin",
                util.vector().topOf(3, 1, 2));
        say(scene, 70, "Right-click it with a Shape Card to set the type. Sneak and right-click with an empty hand to take the card out. Size and the rest are set at the Field Architect's Table",
                util.vector().blockSurface(util.grid().at(3, 1, 2), Direction.NORTH));
        say(scene, 70, "Dome leaves the underside open. Bubble covers all sides. Hull Skin needs an assembled ship",
                util.vector().topOf(3, 1, 2));
        say(scene, 70, "Fit a Rebound Perk Card to Bubble. Reflected shots cost Pulse",
                util.vector().topOf(1, 1, 2));
        scene.markAsFinished();
    }

    public static void architectTable(SceneBuilder scene, SceneBuildingUtil util) {
        start(scene, "architect_table", "Editing a field at the Field Architect's Table");
        core(scene, util);
        scene.world().showSection(util.select().position(3, 1, 2), Direction.DOWN);
        scene.idle(15);
        say(scene, 70, "Place the Field Architect's Table on the bus and right-click it. Everything is set with buttons and sliders", util.vector().topOf(3, 1, 2));
        say(scene, 80, "Look tab: style, colour and intensity. Shape tab: shield type, size and strength",
                util.vector().topOf(3, 1, 2));
        say(scene, 80, "Passage tab: what may cross the field. Sides tab: open a side on purpose, like the bottom to land a ship, and read the last hits",
                util.vector().topOf(3, 1, 2));
        say(scene, 70, "Bigger, stronger and more solid fields cost more FE. Turn on Live to see each change on the real field at once",
                util.vector().topOf(1, 1, 2));
        scene.markAsFinished();
    }

    public static void impactSensor(SceneBuilder scene, SceneBuildingUtil util) {
        start(scene, "impact_sensor", "Reacting to hits with the Field Impact Sensor");
        core(scene, util);
        scene.world().showSection(util.select().fromTo(3, 1, 2, 4, 1, 2), Direction.DOWN);
        scene.idle(15);
        say(scene, 70, "The Field Impact Sensor gives a redstone signal whenever the field is hit", util.vector().topOf(3, 1, 2));
        BlockPos sensor = util.grid().at(3, 1, 2), lamp = util.grid().at(4, 1, 2);
        scene.world().modifyBlock(sensor, s -> s.setValue(ImpactSensorBlock.POWER, 15), false);
        scene.world().modifyBlock(lamp, s -> s.setValue(RedstoneLampBlock.LIT, true), false);
        scene.effects().indicateRedstone(sensor);
        scene.idle(20);
        scene.world().modifyBlock(sensor, s -> s.setValue(ImpactSensorBlock.POWER, 0), false);
        scene.world().modifyBlock(lamp, s -> s.setValue(RedstoneLampBlock.LIT, false), false);
        scene.idle(10);
        say(scene, 70, "Stronger hits give a stronger signal. Comparators read it too", util.vector().topOf(4, 1, 2));
        scene.world().modifyBlock(sensor, s -> s.setValue(ImpactSensorBlock.MODE, ImpactSensorBlock.Mode.ALARM), false);
        say(scene, 80, "Right-click it with an empty hand to change mode: a pulse per hit, an alarm that stays on for 5 seconds, or directional",
                util.vector().topOf(3, 1, 2));
        scene.markAsFinished();
    }

    public static void fieldLink(SceneBuilder scene, SceneBuildingUtil util) {
        start(scene, "field_link", "Remote control with the Field Link");
        core(scene, util);
        scene.world().showSection(util.select().position(3, 1, 2), Direction.DOWN);
        scene.idle(15);
        say(scene, 70, "The Field Link joins the bus and talks on a Redstone Link frequency", util.vector().topOf(3, 1, 2));
        say(scene, 70, "Put two items in its front slots to set the frequency, exactly like a Redstone Link",
                util.vector().blockSurface(util.grid().at(3, 1, 2), Direction.SOUTH));
        say(scene, 80, "The dial below the slots picks its job: listen for a signal, like standby, size or strength, or send one, like integrity or hits",
                util.vector().topOf(3, 1, 2));
        say(scene, 70, "Engineer's Goggles on the link tell you what its signal means right now", util.vector().topOf(3, 1, 2));
        scene.markAsFinished();
    }

    public static void signalInterface(SceneBuilder scene, SceneBuildingUtil util) {
        start(scene, "signal_interface", "Standby and readings with the Signal Interface");
        core(scene, util);
        scene.world().showSection(util.select().fromTo(3, 1, 2, 3, 2, 2), Direction.DOWN);
        scene.idle(15);
        say(scene, 70, "A redstone signal on the Signal Interface puts the field in standby", util.vector().topOf(3, 2, 2));
        scene.world().toggleRedstonePower(util.select().position(3, 2, 2));
        scene.world().modifyBlock(util.grid().at(3, 1, 2), s -> s.setValue(LampModuleBlock.STATUS, LampStatus.STANDBY), false);
        scene.effects().indicateRedstone(util.grid().at(3, 2, 2));
        scene.idle(10);
        say(scene, 70, "Standby drops the field gently, without a collapse or a lockout. Turn the signal off to raise it again",
                util.vector().topOf(1, 1, 2));
        scene.world().toggleRedstonePower(util.select().position(3, 2, 2));
        scene.world().modifyBlock(util.grid().at(3, 1, 2), s -> s.setValue(LampModuleBlock.STATUS, LampStatus.ACTIVE), false);
        scene.idle(10);
        say(scene, 70, "Comparators next to it read the field's integrity. Its two dials pick other commands and readings",
                util.vector().blockSurface(util.grid().at(3, 1, 2), Direction.EAST));
        scene.markAsFinished();
    }

    public static void threatRelay(SceneBuilder scene, SceneBuildingUtil util) {
        start(scene, "threat_relay", "Raising the field when enemies come with the Threat Relay");
        core(scene, util);
        scene.world().showSection(util.select().position(3, 1, 2), Direction.DOWN);
        scene.idle(15);
        say(scene, 80, "Linked to a Create Radar network, the Threat Relay drops the field to standby while no hostile is around, saving energy",
                util.vector().topOf(3, 1, 2));
        say(scene, 70, "When a hostile comes into range, the field comes up again", util.vector().topOf(1, 1, 2));
        say(scene, 70, "If the field is split into sides, the side facing the nearest threat gets the most regeneration", util.vector().topOf(3, 1, 2));
        scene.markAsFinished();
    }

    private static void cells(SceneBuilder scene, SceneBuildingUtil util, double... charge) {
        scene.world().modifyBlockEntityNBT(util.select().position(3, 1, 2), EmergencyRackBlockEntity.class, tag -> {
            for (int i = 0; i < charge.length; i++) {
                tag.putDouble("Cell" + i, charge[i] * EmergencyRackBlockEntity.capacity());
            }
        });
    }

    public static void emergencyRack(SceneBuilder scene, SceneBuildingUtil util) {
        start(scene, "emergency_rack", "Saving a field with the Emergency Rack");
        core(scene, util);
        scene.world().showSection(util.select().position(3, 1, 2), Direction.DOWN);
        scene.idle(15);
        cells(scene, util, 1);
        scene.idle(5);
        cells(scene, util, 1, 1);
        scene.idle(5);
        cells(scene, util, 1, 1, 1);
        say(scene, 80, "An Emergency Rack on the bus holds four Emergency Cells. Right-click it with a cell to put it in", util.vector().topOf(3, 1, 2));
        scene.overlay().showOutline(PonderPalette.RED, "field", util.select().position(1, 1, 2), 30);
        scene.idle(10);
        cells(scene, util, 0, 1, 1);
        say(scene, 80, "When a hit would bring the field down, a full cell stops the collapse and gives back up to 35%% of the field", util.vector().blockSurface(util.grid().at(3, 1, 2), Direction.NORTH));
        say(scene, 60, "After that, 30 seconds must pass before a cell can save this field again", util.vector().topOf(1, 1, 2));
        for (int i = 1; i <= 10; i++) {
            cells(scene, util, i / 10.0, 1, 1);
            scene.idle(4);
        }
        say(scene, 80, "A used cell is spent, not lost. While the field is healthy, spare Pulse charges it again", util.vector().blockSurface(util.grid().at(3, 1, 2), Direction.NORTH));
        say(scene, 60, "If the FE supply fails, the cells keep the field alive for a while", util.vector().topOf(1, 1, 2));
        say(scene, 80, "A wrench links your racks within 128 blocks. A field about to fall can then get a cell from the nearest one", util.vector().topOf(3, 1, 2));
        scene.markAsFinished();
    }

    private static void hose(SceneBuilder scene, BlockPos dock, BlockPos ship, boolean joined) {
        scene.world().modifyBlockEntity(dock, MooringCouplerBlockEntity.class, c -> c.pose(joined ? ship : null, joined ? -2000 : 0));
        scene.world().modifyBlockEntity(ship, MooringCouplerBlockEntity.class, c -> c.pose(joined ? dock : null, joined ? 1800 : 0));
    }

    public static void mooringCoupler(SceneBuilder scene, SceneBuildingUtil util) {
        start(scene, "mooring_coupler", "Charging a docked ship with the Mooring Coupler");
        BlockPos dock = util.grid().at(1, 1, 2), ship = util.grid().at(3, 1, 2);
        scene.world().showSection(util.select().fromTo(0, 1, 1, 0, 1, 2), Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(util.select().position(dock), Direction.WEST);
        scene.idle(15);
        say(scene, 80, "A Mooring Coupler passes FE from the field of your base to the field of a docked ship", util.vector().topOf(dock));
        ElementLink<WorldSectionElement> hull = scene.world().showIndependentSection(util.select().fromTo(3, 1, 0, 4, 2, 3), Direction.WEST);
        scene.world().moveSection(hull, util.vector().of(3, 1, 0), 0);
        scene.idle(10);
        scene.world().moveSection(hull, util.vector().of(-3, -1, 0), 40);
        scene.idle(45);
        say(scene, 70, "Put one on the Field Bus of each field, with the plugs facing each other", util.vector().topOf(ship));
        hose(scene, dock, ship, true);
        scene.idle(10);
        say(scene, 70, "When both rest within 8 blocks for 2 seconds, a hose joins them", util.vector().centerOf(2, 1, 2));
        say(scene, 80, "One tenth of the FE is lost on the way. The field that gives always keeps a quarter of its store", util.vector().topOf(0, 1, 1));
        say(scene, 70, "The value box chooses what it does: automatic, only give, only take or off", util.vector().blockSurface(dock, Direction.NORTH));
        say(scene, 60, "Only a field whose owner trusts you, or is on your team, gives you FE", util.vector().topOf(dock));
        hose(scene, dock, ship, false);
        scene.world().moveSection(hull, util.vector().of(3, 1, 0), 40);
        scene.idle(10);
        say(scene, 50, "The hose lets go when the ship leaves", util.vector().topOf(dock));
        scene.markAsFinished();
    }

    private static void paid(SceneBuilder scene, SceneBuildingUtil util, BlockPos meter, long left, long full, boolean runs) {
        scene.world().modifyBlockEntityNBT(util.select().position(meter), ServiceMeterBlockEntity.class, tag -> {
            tag.putLong("Left", left);
            tag.putLong("Full", full);
            tag.putBoolean("Runs", runs);
        });
        scene.world().modifyBlock(meter, s -> s.setValue(ServiceMeterBlock.POWERED, left > 0), false);
    }

    public static void serviceMeter(SceneBuilder scene, SceneBuildingUtil util) {
        start(scene, "service_meter", "Selling protection with the Service Meter");
        BlockPos generator = util.grid().at(1, 1, 2), meter = util.grid().at(2, 1, 2), lamp = util.grid().at(3, 1, 2), button = util.grid().at(2, 2, 2);
        scene.world().showSection(util.select().position(meter), Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(util.select().position(lamp), Direction.WEST);
        scene.idle(15);
        say(scene, 80, "A Service Meter sells running time. While paid time is left, it gives a redstone signal to every side but its top", util.vector().blockSurface(meter, Direction.NORTH));
        scene.world().showSection(util.select().position(button), Direction.DOWN);
        scene.idle(10);
        say(scene, 80, "Stand something on it that gives a pulse when it is paid. The Brass Depositor of Create: Numismatics does, and so does a button", util.vector().topOf(meter));
        scene.world().toggleRedstonePower(util.select().position(button));
        scene.effects().indicateRedstone(button);
        paid(scene, util, meter, 36000, 36000, true);
        scene.world().modifyBlock(lamp, s -> s.setValue(RedstoneLampBlock.LIT, true), false);
        scene.idle(10);
        scene.world().toggleRedstonePower(util.select().position(button));
        say(scene, 80, "Every pulse on its top is one payment and buys time. Set how much on its two sides", util.vector().blockSurface(meter, Direction.WEST));
        scene.world().showSection(util.select().position(generator), Direction.EAST);
        scene.idle(10);
        scene.world().modifyBlock(generator, s -> s.setValue(BlockStateProperties.LIT, true), false);
        paid(scene, util, meter, 24000, 36000, true);
        say(scene, 80, "Next to a Shield Generator, that keeps the field on for as long as it is paid. The dial shows how much is left", util.vector().topOf(generator));
        paid(scene, util, meter, 24000, 36000, false);
        say(scene, 70, "On the bus or next to the generator, the time stands still while the field is down", util.vector().blockSurface(meter, Direction.NORTH));
        paid(scene, util, meter, 900, 36000, true);
        scene.idle(25);
        paid(scene, util, meter, 0, 36000, false);
        scene.world().modifyBlock(lamp, s -> s.setValue(RedstoneLampBlock.LIT, false), false);
        scene.world().modifyBlock(generator, s -> s.setValue(BlockStateProperties.LIT, false), false);
        say(scene, 70, "When the time is over, the signal stops and the field switches off without a penalty", util.vector().topOf(generator));
        say(scene, 70, "When no more time fits, it locks what stands on it, so nobody pays for nothing", util.vector().topOf(meter));
        scene.markAsFinished();
    }

    private static void ward(SceneBuilder scene, BlockPos plate, float fill, boolean holding) {
        scene.world().modifyBlockEntity(plate, WardPlateBlockEntity.class, w -> w.pose(new FieldReport.Ward(true, holding, 0, 0, 0, 6, fill)));
    }

    public static void wardPlate(SceneBuilder scene, SceneBuildingUtil util) {
        start(scene, "ward_plate", "Marking the place that must hold with the Ward Plate");
        core(scene, util);
        BlockPos plate = util.grid().at(3, 1, 1);
        scene.world().showSection(util.select().position(3, 1, 2), Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(util.select().position(plate), Direction.SOUTH);
        scene.idle(15);
        say(scene, 80, "A Ward Plate marks the one place of a field that must hold: an engine, a cockpit or a gate. It lies flat on the bus or on a module", util.vector().blockSurface(plate, Direction.NORTH));
        ward(scene, plate, 0.1f, false);
        say(scene, 80, "A hit within 6 blocks of it costs the field up to 40%% less. Pulse pays for that part", util.vector().blockSurface(plate, Direction.NORTH));
        for (int i = 2; i <= 10; i++) {
            ward(scene, plate, i / 10f, false);
            scene.idle(3);
        }
        say(scene, 80, "A healthy field fills the plate's own store, up to a tenth of its integrity. The plate shows how full it is", util.vector().blockSurface(plate, Direction.NORTH));
        scene.overlay().showOutline(PonderPalette.RED, "field", util.select().position(1, 1, 2), 60);
        ward(scene, plate, 1, true);
        say(scene, 80, "If the field falls while the store is at least half full, everything opens except the place around the plate", util.vector().blockSurface(plate, Direction.NORTH));
        for (int i = 9; i >= 0; i--) {
            ward(scene, plate, i / 10f, i > 0);
            scene.idle(4);
        }
        say(scene, 70, "It holds for 10 seconds at most, less when it is hit. Then the field collapses as usual", util.vector().topOf(1, 1, 2));
        say(scene, 60, "A field has one ward. A second plate waits and does nothing", util.vector().blockSurface(plate, Direction.NORTH));
        scene.markAsFinished();
    }

    public static void energyPort(SceneBuilder scene, SceneBuildingUtil util) {
        BlockPos part = util.grid().at(3, 1, 2);
        start(scene, "energy_port", "Feeding a big field through a Field Energy Port");
        core(scene, util);
        say(scene, 70, "A generator's own body takes only so much FE. The Small one takes 500 FE per tick",
                util.vector().topOf(1, 1, 2));
        scene.world().showSection(util.select().position(part), Direction.DOWN);
        scene.idle(15);
        say(scene, 80, "Each Field Energy Port on the bus adds its own rate to that. It takes no module slot",
                util.vector().topOf(part));
        say(scene, 70, "Connect an FE cable or a battery to any side. The port never gives FE back",
                util.vector().blockSurface(part, Direction.NORTH));
        scene.overlay().showControls(util.vector().topOf(part), Pointing.DOWN, 50).rightClick();
        say(scene, 70, "Hold right-click on the port to set its limit. At 0 it is closed",
                util.vector().topOf(part));
        scene.markAsFinished();
    }

    public static void lightningCollector(SceneBuilder scene, SceneBuildingUtil util) {
        BlockPos part = util.grid().at(3, 1, 2);
        start(scene, "lightning_collector", "Catching lightning with a Lightning Rod Collector");
        core(scene, util);
        scene.world().showSection(util.select().fromTo(3, 1, 2, 3, 2, 2), Direction.DOWN);
        scene.idle(15);
        say(scene, 70, "A Lightning Rod Collector uses the bolts that strike a lightning rod on it or next to it",
                util.vector().topOf(3, 2, 2));
        BlockPos rod = part.above();
        scene.world().modifyBlock(rod, s -> s.setValue(BlockStateProperties.POWERED, true), false);
        scene.effects().emitParticles(util.vector().topOf(rod), scene.effects().simpleParticleEmitter(ParticleTypes.ELECTRIC_SPARK, new Vec3(0, 0.1, 0)), 12, 4);
        scene.idle(8);
        scene.world().modifyBlock(rod, s -> s.setValue(BlockStateProperties.POWERED, false), false);
        say(scene, 70, "One bolt gives the field 30,000 Pulse",
                util.vector().topOf(part));
        scene.world().showSection(util.select().fromTo(2, 1, 1, 3, 1, 1), Direction.SOUTH);
        scene.idle(15);
        say(scene, 80, "What the store cannot hold hits the field as energy damage. Flywheel Capacitors make room for it",
                util.vector().topOf(3, 1, 1));
        say(scene, 70, "Lightning that falls through the field's shell feeds it in the same way",
                util.vector().topOf(1, 1, 2));
        scene.markAsFinished();
    }

    public static void overchargeCoil(SceneBuilder scene, SceneBuildingUtil util) {
        BlockPos part = util.grid().at(3, 1, 2);
        start(scene, "overcharge_coil", "Going above the maximum with an Overcharge Coil");
        core(scene, util);
        scene.world().showSection(util.select().position(part), Direction.DOWN);
        scene.idle(15);
        say(scene, 70, "An Overcharge Coil works while the field is full and has Pulse",
                util.vector().topOf(part));
        say(scene, 80, "It builds temporary integrity above the maximum: 2%% per second for each coil, up to 30%%",
                util.vector().blockSurface(part, Direction.NORTH));
        say(scene, 70, "That costs twice the Pulse of regeneration, and it fades by 1%% per second",
                util.vector().blockSurface(part, Direction.NORTH));
        say(scene, 60, "A hit takes the overcharge first",
                util.vector().topOf(1, 1, 2));
        scene.markAsFinished();
    }

    public static void sectorDistributor(SceneBuilder scene, SceneBuildingUtil util) {
        BlockPos part = util.grid().at(3, 1, 2);
        start(scene, "sector_distributor", "Making one side stronger with a Sector Distributor");
        core(scene, util);
        scene.world().showSection(util.select().position(part), Direction.DOWN);
        scene.idle(15);
        say(scene, 70, "A Sector Distributor divides the shield's strength between its six sides",
                util.vector().topOf(part));
        scene.overlay().showControls(util.vector().topOf(part), Pointing.DOWN, 50).rightClick();
        say(scene, 70, "Right-click it to give each side its share and its look",
                util.vector().topOf(part));
        scene.world().showSection(util.select().position(4, 1, 2), Direction.WEST);
        scene.idle(15);
        scene.world().toggleRedstonePower(util.select().position(4, 1, 2));
        scene.effects().indicateRedstone(util.grid().at(4, 1, 2));
        scene.overlay().showOutline(PonderPalette.GREEN, "side", util.select().position(4, 1, 2), 70);
        say(scene, 80, "A redstone pulse on one of its faces makes the side it points to hold 50%% more for 3 seconds. The other sides give that up",
                util.vector().blockSurface(part, Direction.EAST));
        scene.world().toggleRedstonePower(util.select().position(4, 1, 2));
        scene.markAsFinished();
    }

    public static void fieldAnalyzer(SceneBuilder scene, SceneBuildingUtil util) {
        BlockPos part = util.grid().at(3, 1, 2);
        start(scene, "field_analyzer", "Reading a field with the Field Analyzer");
        core(scene, util);
        scene.world().showSection(util.select().position(part), Direction.DOWN);
        scene.idle(15);
        say(scene, 70, "The glass of a Field Analyzer shows the field's integrity and state from afar",
                util.vector().blockSurface(part, Direction.NORTH));
        scene.overlay().showControls(util.vector().topOf(part), Pointing.DOWN, 50).rightClick();
        say(scene, 80, "Right-click it. The simple view tells what is wrong and what to do about it",
                util.vector().blockSurface(part, Direction.NORTH));
        say(scene, 70, "The advanced view has the last 60 seconds, a map of the breaches and the last hits",
                util.vector().blockSurface(part, Direction.NORTH));
        say(scene, 50, "It takes no module slot",
                util.vector().topOf(part));
        scene.markAsFinished();
    }

    public static void modules(SceneBuilder scene, SceneBuildingUtil util) {
        start(scene, "modules", "More Bulwark modules");
        scene.world().showSection(util.select().position(1, 1, 2), Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(util.select().fromTo(2, 1, 2, 3, 1, 2), Direction.DOWN);
        scene.idle(15);
        scene.world().showSection(util.select().position(2, 1, 1), Direction.DOWN);
        scene.idle(10);
        say(scene, 60, "Flywheel Capacitors store Pulse", util.vector().topOf(2, 1, 1));
        scene.world().showSection(util.select().position(2, 1, 3), Direction.DOWN);
        scene.idle(10);
        say(scene, 60, "Radiator Fins cool the coils: every face open to the air counts", util.vector().topOf(2, 1, 3));
        scene.world().showSection(util.select().position(3, 1, 1), Direction.DOWN);
        scene.idle(10);
        say(scene, 60, "A Pattern Projector sets the field's look. Style Cards change it", util.vector().topOf(3, 1, 1));
        scene.world().showSection(util.select().position(3, 1, 3), Direction.DOWN);
        scene.idle(10);
        say(scene, 70, "A Frequency Modulator sets a frequency: shots from your side's fields on the same frequency pass through",
                util.vector().topOf(3, 1, 3));
        scene.markAsFinished();
    }

    public static void fieldAnchor(SceneBuilder scene, SceneBuildingUtil util) {
        BlockPos generator = new BlockPos(1, 1, 3), anchor = new BlockPos(3, 1, 1);
        start(scene, "field_anchor", "A shield far from its generator");
        scene.world().showSection(util.select().position(generator), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showControls(util.vector().topOf(generator), Pointing.DOWN, 50).rightClick()
                .withItem(AnchorRegistry.FIELD_ANCHOR.asStack());
        say(scene, 70, "Right-click a running generator with a Field Anchor to link them", util.vector().blockSurface(generator, Direction.SOUTH));
        scene.world().showSection(util.select().position(anchor), Direction.DOWN);
        scene.idle(10);
        anchorLine(scene, util, anchor, LinkState.SUPPLIED);
        scene.overlay().showLine(PonderPalette.BLUE, util.vector().topOf(generator), util.vector().topOf(anchor), 170);
        say(scene, 80, "Then stake it down up to 96 blocks away. It draws its FE from the generator: no fuel, no cables, no Field Bus",
                util.vector().topOf(anchor));
        say(scene, 60, "The longer the line, the more FE is lost on the way", util.vector().topOf(anchor));
        scene.world().hideSection(util.select().position(generator), Direction.UP);
        scene.idle(15);
        anchorLine(scene, util, anchor, LinkState.GONE);
        say(scene, 80, "If the line is cut, its lamp turns orange. The field stays up on the anchor's own store",
                util.vector().topOf(anchor));
        scene.overlay().showControls(util.vector().topOf(anchor), Pointing.DOWN, 60).rightClick()
                .withItem(BulwarkRegistry.EMERGENCY_CELL.asStack());
        say(scene, 80, "Emergency Cells put in by hand, funnel or hopper keep it running longer. It leaves the spent cells for a rack to charge",
                util.vector().blockSurface(anchor, Direction.NORTH));
        say(scene, 70, "Sneak and right-click it with a wrench to pack it up: it keeps its link and its charge", util.vector().topOf(anchor));
        scene.markAsFinished();
    }

    private static void anchorLine(SceneBuilder scene, SceneBuildingUtil util, BlockPos anchor, LinkState line) {
        scene.world().modifyBlockEntityNBT(util.select().position(anchor), FieldAnchorBlockEntity.class,
                tag -> tag.putIntArray("Shown", new int[]{line.ordinal(), 40, 0, 0, 0, 0, 0, 0}));
    }

    public static void fieldReactor(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        BlockPos console = new BlockPos(2, 2, 1), drive = new BlockPos(2, 3, 2), injector = new BlockPos(1, 3, 0);
        BlockPos coupling = new BlockPos(3, 1, 0), circulator = new BlockPos(0, 2, 2);
        start(scene, "field_reactor", "Feeding big shields with the Field Reactor");
        scene.world().showSection(util.select().fromTo(1, 1, 1, 3, 1, 3), Direction.DOWN);
        scene.idle(15);
        say(scene, 70, "A Field Reactor is a vessel of casings, 3 x 3 wide. Nine casings make its base",
                util.vector().topOf(2, 1, 2));
        scene.world().showSection(util.select().position(2, 2, 2), Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(util.select().fromTo(1, 2, 1, 3, 2, 3).substract(util.select().position(2, 2, 2)), Direction.DOWN);
        scene.idle(15);
        say(scene, 90, "Fuel Channels stand in the middle, one to three on top of each other. The console takes the middle of one side",
                util.vector().blockSurface(console, Direction.NORTH));
        scene.world().showSection(util.select().fromTo(1, 3, 1, 3, 3, 3), Direction.DOWN);
        scene.idle(15);
        reactorShell(scene);
        reactor(scene, console, ReactorState.STANDBY, 0, ReactorRules.AMBIENT);
        scene.effects().indicateSuccess(console);
        say(scene, 80, "A Rod Drive closes the top. Through goggles, the console shows every block that is still missing",
                util.vector().topOf(drive));
        scene.world().showSection(util.select().position(injector), Direction.SOUTH);
        scene.idle(10);
        scene.overlay().showControls(util.vector().topOf(injector), Pointing.DOWN, 60).rightClick().withItem(ReactorRegistry.EMBER_BRIQUETTE.asStack());
        say(scene, 90, "Machines go on the outside and face away from the vessel. A Fuel Injector takes fuel by hand, funnel or chute",
                util.vector().blockSurface(injector, Direction.NORTH));
        scene.world().showSection(util.select().position(coupling), Direction.SOUTH);
        scene.idle(10);
        scene.world().showSection(util.select().position(4, 1, 0), Direction.DOWN);
        scene.idle(15);
        say(scene, 90, "A Field Coupling feeds one field, over a Field Bus or right beside a generator. Nothing else can draw from the reactor",
                util.vector().blockSurface(coupling, Direction.NORTH));
        reactor(scene, console, ReactorState.WARMING, 0, 200);
        scene.idle(30);
        reactor(scene, console, ReactorState.RUNNING, 0.7, 520);
        say(scene, 80, "It warms up first. Then the rods rise and the output follows what the field needs",
                util.vector().blockSurface(console, Direction.NORTH));
        scene.world().showSection(util.select().fromTo(0, 2, 0, 0, 2, 2), Direction.EAST);
        scene.idle(10);
        scene.world().setKineticSpeed(util.select().fromTo(0, 2, 0, 0, 2, 2), 64);
        say(scene, 90, "Stronger fuel needs cooling. A turning Circulator boils water away, and Radiator Fins on the shell help",
                util.vector().blockSurface(circulator, Direction.WEST));
        reactor(scene, console, ReactorState.TRIPPED, 0, ReactorRules.TRIP);
        say(scene, 90, "When it gets too hot it drops its rods, vents and loses the fuel in its core. No block is harmed",
                util.vector().topOf(drive));
        reactor(scene, console, ReactorState.RUNNING, 0.7, 520);
        scene.idle(40);
        reactor(scene, console, ReactorState.OFF, 0, 480);
        scene.effects().indicateRedstone(drive);
        say(scene, 80, "A redstone signal at the console or the Rod Drive also stops it at once",
                util.vector().topOf(drive));
        scene.markAsFinished();
    }

    private static void reactorShell(SceneBuilder scene) {
        for (int y = 0; y < 3; y++) {
            for (ReactorCell cell : ReactorCell.values()) {
                int layer = y - 1;
                if (cell != ReactorCell.NONE) {
                    scene.world().modifyBlock(new BlockPos(2 + cell.dx, 1 + y, 2 + cell.dz), s -> s.getBlock() instanceof ReactorCasingBlock
                            ? s.setValue(ReactorCasingBlock.CELL, cell).setValue(ReactorCasingBlock.LAYER, ReactorStructure.layer(layer, 1))
                            : s.getBlock() instanceof ReactorCoreBlock ? s.setValue(ReactorCoreBlock.FORMED, true) : s, false);
                }
            }
        }
    }

    private static void reactor(SceneBuilder scene, BlockPos console, ReactorState state, double level, double temperature) {
        scene.world().modifyBlockEntity(console, ReactorConsoleBlockEntity.class, c -> c.pose(state, level, temperature));
    }
}
