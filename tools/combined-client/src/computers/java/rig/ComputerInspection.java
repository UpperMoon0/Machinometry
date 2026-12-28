package rig;

import com.nstut.machinometry.computer.ReadingPeripheral;
import dan200.computercraft.api.peripheral.PeripheralCapability;
import dan200.computercraft.shared.computer.blocks.AbstractComputerBlockEntity;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.StandardOpenOption;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("inspection_rig")
@PrefixGameTestTemplate(false)
public final class ComputerInspection {
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void readMeters(GameTestHelper test) {
        var world = test.getLevel();
        var pos = test.absolutePos(new BlockPos(3, 2, 3));
        int checked = 0;
        for (var id : BuiltInRegistries.BLOCK.keySet()) {
            if (!id.getNamespace().startsWith("machinometry")) continue;
            world.setBlockAndUpdate(pos, BuiltInRegistries.BLOCK.get(id).defaultBlockState());
            for (Direction side : Direction.values()) {
                var peripheral = world.getCapability(PeripheralCapability.get(), pos, side);
                test.assertTrue(peripheral instanceof ReadingPeripheral, "Missing peripheral " + id + " " + side);
                var reading = ((ReadingPeripheral) peripheral).getReading();
                test.assertTrue(id.toString().equals(reading.get("id")), "Unexpected identity " + id + " " + reading);
                test.assertTrue(reading.containsKey("available"), "Missing availability " + id);
            }
            var old = (ReadingPeripheral) world.getCapability(PeripheralCapability.get(), pos, Direction.DOWN);
            world.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            test.assertTrue(!old.isAvailable(), "Stale peripheral " + id);
            checked++;
        }
        test.assertTrue(checked == 121, "Unexpected count " + checked);
        System.out.println("Checked all six computer interfaces on " + checked + " instruments");
        world.setBlockAndUpdate(pos, BuiltInRegistries.BLOCK.get(ResourceLocation.parse("machinometry:item_flow_meter")).defaultBlockState());
        world.setBlockAndUpdate(pos.east(), BuiltInRegistries.BLOCK.get(ResourceLocation.parse("computercraft:computer_normal")).defaultBlockState());
        var tile = (AbstractComputerBlockEntity) world.getBlockEntity(pos.east());
        var computer = tile.createServerComputer();
        var mount = computer.createRootMount();
        String program = """
                local m = assert(peripheral.find("machinometry"))
                local r = m.getReading()
                assert(m.isAvailable() and r.available and r.kind == "flow")
                assert(r.id == "machinometry:item_flow_meter" and r.totalExact == "0")
                os.setComputerLabel("meter-ok")
                """;
        try (var file = mount.openFile("startup.lua", Set.of(StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING))) {
            var bytes = StandardCharsets.UTF_8.encode(program);
            while (bytes.hasRemaining()) file.write(bytes);
        } catch (IOException ex) {
            throw new AssertionError(ex);
        }
        computer.turnOn();
        test.succeedWhen(() -> test.assertTrue("meter-ok".equals(computer.getLabel()), "Lua did not confirm the reading"));
    }
}
