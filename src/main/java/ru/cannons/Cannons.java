package ru.cannons;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.Optional;

@Mod(Cannons.ID)
public class Cannons {
    public static final String ID = "medievalcannons";

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);

    public static final RegistryObject<Block> FALCONET = cannon("falconet", CannonType.FALCONET);
    public static final RegistryObject<Block> BOMBARD = cannon("bombard", CannonType.BOMBARD);
    public static final RegistryObject<Block> CULVERIN = cannon("culverin", CannonType.CULVERIN);
    public static final RegistryObject<Block> TRIPLE_CANNON = cannon("triple_cannon", CannonType.TRIPLE_CANNON);
    public static final RegistryObject<Block> TRENCH_MORTAR = cannon("trench_mortar", CannonType.TRENCH_MORTAR);
    public static final RegistryObject<Block> TRENCH_GUN = cannon("trench_gun", CannonType.TRENCH_GUN);
    public static final RegistryObject<Block> GAS_SPRAYER = cannon("gas_sprayer", CannonType.GAS_SPRAYER);

    // Сила взрыва заряда и поджигает ли он
    public static final RegistryObject<Item> CANNONBALL = ITEMS.register("cannonball", () -> new ShellItem(3.0F, false));
    public static final RegistryObject<Item> BOMB = ITEMS.register("bomb", () -> new ShellItem(5.0F, false));
    public static final RegistryObject<Item> FIRE_SHELL = ITEMS.register("fire_shell", () -> new ShellItem(2.5F, true));

    // 10 взрывов силой 4 = как 10 динамитов сразу
    public static final RegistryObject<Item> HELL_BOMB = ITEMS.register("hell_bomb", () -> new ShellItem(4.0F, false, 10, 4));

    // только для трёхствольной пушки: один снаряд = 20 динамитов
    public static final RegistryObject<Item> HEAVY_BOMB = ITEMS.register("heavy_bomb", () -> new ShellItem(4.0F, false, 20, 3));

    public static final RegistryObject<Item> MORTAR_BOMB = ITEMS.register("mortar_bomb",
            () -> new ShellItem(3.5F, false).bigSmoke());
    public static final RegistryObject<Item> TRENCH_SHELL = ITEMS.register("trench_shell",
            () -> new ShellItem(2.5F, false).bigSmoke());

    public static final RegistryObject<Item> GAS_CANISTER = ITEMS.register("gas_canister",
            () -> new Item(new Item.Properties().stacksTo(16)));
    public static final RegistryObject<Item> GAS_MASK = ITEMS.register("gas_mask",
            () -> new GasMaskItem());

    public static final RegistryObject<EntityType<ShellEntity>> SHELL = ENTITIES.register("shell",
            () -> EntityType.Builder.<ShellEntity>of(ShellEntity::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F).clientTrackingRange(12).updateInterval(1).build("shell"));

    public static final RegistryObject<BlockEntityType<CannonBlockEntity>> CANNON_BE = BLOCK_ENTITIES.register("cannon",
            () -> BlockEntityType.Builder.of(CannonBlockEntity::new, FALCONET.get(), BOMBARD.get(), CULVERIN.get(), TRIPLE_CANNON.get(),
                    TRENCH_MORTAR.get(), TRENCH_GUN.get(), GAS_SPRAYER.get()).build(null));

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(ID, "main"), () -> "1", "1"::equals, "1"::equals);

    private static RegistryObject<Block> cannon(String name, CannonType type) {
        RegistryObject<Block> block = BLOCKS.register(name, () -> new CannonBlock(type,
                BlockBehaviour.Properties.of().strength(3.0F, 1200.0F).sound(SoundType.METAL).noOcclusion()));
        ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties().stacksTo(1)));
        return block;
    }

    public Cannons() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        BLOCK_ENTITIES.register(bus);
        bus.addListener(this::creativeTab);
        MinecraftForge.EVENT_BUS.addListener(this::sneakClick);
        MinecraftForge.EVENT_BUS.addListener(this::unlockRecipes);
        CHANNEL.registerMessage(1, ShakePacket.class, ShakePacket::encode, ShakePacket::decode,
                ShakePacket::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(2, UsePacket.class, UsePacket::encode, UsePacket::decode,
                UsePacket::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(0, ScrollPacket.class, ScrollPacket::encode, ScrollPacket::decode,
                ScrollPacket::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    private void creativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            ITEMS.getEntries().forEach(item -> event.accept(item.get()));
        }
    }

    // Все рецепты мода сразу видны в книге рецептов верстака
    private void unlockRecipes(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            player.awardRecipes(player.server.getRecipeManager().getRecipes().stream()
                    .filter(recipe -> recipe.getId().getNamespace().equals(ID))
                    .toList());
        }
    }

    // Чтобы Shift + ПКМ по пушке работал, даже если в руке что-то есть
    private void sneakClick(PlayerInteractEvent.RightClickBlock event) {
        if (event.getEntity().isShiftKeyDown()
                && event.getLevel().getBlockState(event.getPos()).getBlock() instanceof CannonBlock) {
            event.setUseBlock(Event.Result.ALLOW);
        }
    }
}
