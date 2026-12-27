package org.brahypno.noonworld;

import net.minecraft.world.SimpleContainer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

final class StudyMenu extends AbstractContainerMenu {
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, Noonworld.MODID);
    static final RegistryObject<MenuType<StudyMenu>> TYPE = MENUS.register("study",
            () -> new MenuType<>((id,inv) -> new StudyMenu(id,inv,ContainerLevelAccess.NULL), FeatureFlags.VANILLA_SET));

    static void register(IEventBus bus) {
        MENUS.register(bus);
    }

    private final SimpleContainer table = new SimpleContainer(2);
    private final ContainerLevelAccess access;

    StudyMenu(int id, Inventory inventory, ContainerLevelAccess access) {
        super(TYPE.get(),id);
        this.access = access;
        addDataSlot(low);
        addDataSlot(high);
        addSlot(new Slot(table,0,13,55) {
            @Override public boolean mayPlace(ItemStack stack) {
                return isBook(stack);
            }
        });
        addSlot(new Slot(table,1,13,93));
        for (int row=0;row<3;row++) for (int col=0;col<9;col++)
            addSlot(new Slot(inventory,9+row*9+col,80+col*18,158+row*18));
        for (int col=0;col<9;col++) addSlot(new Slot(inventory,col,80+col*18,216));
    }

    private final DataSlot low = DataSlot.standalone();
    private final DataSlot high = DataSlot.standalone();

    // The timer belongs to this menu. No ticking block entity or persistent item inventory.
    int remaining(long now) {
        return (high.get() << 16 | low.get() & 65535) - (int)now;
    }

    boolean attempted() {
        return low.get()!=0 || high.get()!=0;
    }

    private void deadline(int value) {
        low.set((short)value);
        high.set((short)(value >>> 16));
    }

    static int winter(ItemStack aid, Soul soul) {
        return Aspects.provided(aid).getOrDefault(Aspect.WINTER,0)
                + (soul == null ? 0 : soul.powers.getOrDefault(Aspect.WINTER,0));
    }

    private static boolean has(Inventory inventory, Item type) {
        return inventory.items.stream().anyMatch(stack -> stack.is(type));
    }

    private static void consume(Inventory inventory, Item type) {
        for (var stack : inventory.items) if (stack.is(type)) {
            stack.shrink(1);
            return;
        }
    }

    static boolean supplies(Inventory inventory) {
        return has(inventory,Items.PAPER) && has(inventory,Items.INK_SAC) && has(inventory,Items.STRING);
    }

    @Override
    public boolean clickMenuButton(Player player, int action) {
        if (!(player instanceof ServerPlayer p) || !stillValid(p) || p.isSpectator()
                || p.containerMenu != this || !getCarried().isEmpty()) return false;
        var j = new Journal(p);
        var tag = j.data;
        var book = table.getItem(0);
        var content = Journal.Memory.in(book);
        var memories = Journal.Memory.values();
        if (action >= 0 && action <= 9 || action == 50) {
            if (content == null) return false;
            if (book.is(WoodBlocks.MEMOIR.get()) || tag.getBoolean("read")) {
                if (action!=50 || !j.canRecall(content) || !j.remember(content,20)) return false;
                tag.putLong("recall_"+content.id,j.now()+24000);
            } else {
                if (action == 50) return false;
                if (action == 9) {
                    if (!attempted() || remaining(j.now())<=0 || winter(table.getItem(1),null)<1) return false;
                } else {
                    if (attempted() && remaining(j.now())>0) return false;
                    var soul = Soul.values()[action];
                    var s = soul.state(p);
                    if (s.active()<1) return false;
                    soul.set(p,s.owned(),s.spent()+1,s.sick());
                    if (winter(table.getItem(1),soul)<1) {
                        deadline((int)j.now()+500);
                        return true;
                    }
                }
                deadline(0);
                tag.putBoolean("read",true);
                tag.putBoolean("insight",true);
            }
        } else if (action == 20 || action == 21) {
            if (!tag.getBoolean("learned") || tag.contains("path")) return false;
            Soul soul = action == 20 ? Soul.TRIST : Soul.CHOR;
            var state = soul.state(p);
            if (state.owned()>=64) return false;
            tag.putString("path", action == 20 ? "requiem" : "vigil");
            var base = Aspects.base(p);
            base.put("study",tag);
            Aspects.store(p,base);
            soul.set(p,state.owned()+1,state.spent(),state.sick());
            return true;
        } else {
            if (action < 10 || action >= 50 || action%10 >= memories.length) return false;
            var m = memories[action%10];
            if (!j.held(m)) return false;
            switch (action/10) {
                case 1 -> {
                    if (!tag.getBoolean("insight") || tag.getBoolean("learned") || m.aspect!=Aspect.WINTER) return false;
                    j.forget(m);
                    tag.putBoolean("learned",true);
                }
                case 3 -> {
                    if (!tag.getBoolean("read") || !supplies(p.getInventory())) return false;
                    var folio = new ItemStack(WoodBlocks.MEMOIR.get());
                    folio.getOrCreateTag().putString("memory",m.id);
                    folio.getOrCreateTag().putInt("paper", p.getRandom().nextInt(3));
                    folio.getOrCreateTag().putString("author",p.getGameProfile().getName());
                    for (Item type : new Item[]{Items.PAPER,Items.INK_SAC,Items.STRING}) consume(p.getInventory(),type);
                    j.forget(m);
                    p.getInventory().placeItemBackInInventory(folio);
                }
                case 4 -> {
                    if (j.pinned(m)) tag.remove("pin");
                    else tag.putString("pin",m.id);
                }
                default -> {return false;}
            }
        }
        j.save(p);
        return true;
    }

    private static boolean isBook(ItemStack stack) {
        return stack.is(WoodBlocks.SILENCE.get()) || stack.is(WoodBlocks.MEMOIR.get());
    }

    @Override public boolean stillValid(Player p) {
        return stillValid(access,p,WoodBlocks.DESK.get());
    }

    @Override public void removed(Player p) {
        super.removed(p);
        access.execute((level,pos) -> clearContainer(p,table));
    }

    @Override public ItemStack quickMoveStack(Player p,int index) {
        var slot = getSlot(index);
        var stack = slot.getItem();
        var prior = stack.copy();
        int target = isBook(stack) ? 0 : 1;
        if (index < 2 ? !moveItemStackTo(stack,2,slots.size(),true)
                : !moveItemStackTo(stack,target,target+1,false)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.set(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(p,stack);
        return prior;
    }
}
