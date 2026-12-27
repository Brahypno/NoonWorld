package org.brahypno.noonworld;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid=Noonworld.MODID, value=Dist.CLIENT, bus=Mod.EventBusSubscriber.Bus.MOD)
public final class StudyScreen extends AbstractContainerScreen<StudyMenu> {
    private static final String[] PAGES = {"read","study","offer","bind"};
    private static final int INK = 0x472131;
    private final Player player;
    private int page;
    private Soul soul;
    private Journal.Memory selected;
    private boolean vigil;
    private int action;
    private Component hint;
    private long turn;

    @SubscribeEvent public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> MenuScreens.register(StudyMenu.TYPE.get(), StudyScreen::new));
    }

    StudyScreen(StudyMenu menu, Inventory inventory, Component title) {
        super(menu,inventory,title);
        player = inventory.player;
        imageWidth = 320;
        imageHeight = 240;
        for (var candidate : Soul.values()) if (candidate.state(player).active()>0) {
            soul = candidate;
            break;
        }
    }

    static Component text(String key) {
        return Component.translatable("desk.noonworld."+key);
    }

    private static ResourceLocation art(String path) {
        return ResourceLocation.fromNamespaceAndPath(Noonworld.MODID,"textures/gui/"+path+".png");
    }

    private static boolean over(int x,int y,int a,int b,int w,int h) {
        return x>=a && x<a+w && y>=b && y<b+h;
    }

    private void center(GuiGraphics g,Component title,int x,int y,int w,int color) {
        center(g,title,x,y,w,color,Integer.MAX_VALUE);
    }

    private void center(GuiGraphics g,Component title,int x,int y,int w,int color,int bottom) {
        var lines = font.split(title,w);
        y=Math.min(y,bottom-lines.size()*10);
        for (var line : lines) {
            g.drawString(font,line,x-font.width(line)/2,y,color,false);
            y+=10;
        }
    }

    private void button(GuiGraphics g,int x,int y,boolean hover,int w,String key,boolean active) {
        int half=w/2;
        g.fill(x-half,y,x+half,y+16,active?0xfff6ca74:0xff916042);
        g.fill(x-half+1,y+1,x+half-1,y+15,!active?0xff694640:hover?0xff29696a:0xff832e46);
        center(g,text(key),x,y+4,w-2,active?0xffedb4:0xecd7af);
    }

    private void rune(GuiGraphics g,int x,int y,int n) {
        for(int i=0;i<n;i++) {
            int k=(i*17+y*13)%19, a=x+i*5;
            g.fill(a,y,a+1,y+5,0xff835536);
            for(int j=0;j<3;j++) if((k&(1<<j))!=0) g.fill(a,y+j*2,a+3,y+j*2+1,0xff835536);
            g.fill(a+2,y+k%3,a+3,y+k%3+3,0xff835536);
        }
    }

    private void drawSpread(GuiGraphics g,Journal j,int mx,int my) {
        var tag = j.data;
        var book = menu.getSlot(0).getItem();
        var memory = Journal.Memory.in(book);
        boolean folio = book.is(WoodBlocks.MEMOIR.get());
        boolean read = folio || tag.getBoolean("read");
        boolean learned = tag.getBoolean("learned");
        var path = tag.getString("path");
        if (!path.isEmpty()) vigil = path.equals("vigil");
        int remaining = menu.attempted()?menu.remaining(j.now()):0;
        boolean burning = remaining>0;
        int paper = book.hasTag()?Math.floorMod(book.getTag().getInt("paper"),3):folio?2:0;
        g.blit(art("desk"+paper),0,0,0,0,320,240,320,240);
        var title = switch(page) {
            case 1 -> text(tag.getBoolean("insight")?"title":"empty");
            case 2 -> text(vigil?"vigil":"requiem");
            case 3 -> text("knot");
            default -> memory==null?this.title:book.getHoverName();
        };
        boolean twoLines=font.width(title)>104;
        center(g,title,99,twoLines?30:33,104,INK);
        g.blit(art("plate"+page),58,twoLines?51:47,0,0,82,80,82,80);
        String head="", body="", key="";
        action=-1;
        switch(page) {
            case 0 -> {
                if(memory==null) {
                    head="book";
                    body="desk";
                } else if(read) {
                    head=memory.id;
                    body=folio?"mem."+memory.id:"verse";
                    key=j.held(memory)?"held":j.canRecall(memory)?"open":"again";
                    if(j.canRecall(memory)) action=50;
                } else {
                    head=burning?"chance":"closed";
                    body=burning?"trial":"clue";
                    int power=StudyMenu.winter(menu.getSlot(1).getItem(),burning?null:soul);
                    boolean available=soul!=null && soul.state(player).active()>0;
                    key=burning?"read":!available?"locked":menu.attempted()?"miss":"readNow";
                    if(burning && power>=1) action=9;
                    else if(!burning && available) action=soul.ordinal();
                    AspectScreen.drawIcon(g,Aspect.WINTER,194,87);
                    center(g,Component.literal(power+" / 1"),227,91,46,INK);
                }
            }
            case 1 -> {
                head=learned?"written":"study";
                body=learned?"idea":tag.getBoolean("insight")?"studyhint":"none";
                if(learned) key="still";
                else if(tag.getBoolean("insight")) {
                    key="write";
                    if(selected!=null && selected.aspect==Aspect.WINTER) action=10+selected.ordinal();
                    if(selected!=null) AspectScreen.drawIcon(g,selected.aspect,212,88);
                }
            }
            case 2 -> {
                head=learned?"still":"offer";
                body=learned?vigil?"beat":"quiet":"start";
                if(learned) {
                    var reward=vigil?Soul.CHOR:Soul.TRIST;
                    if(path.isEmpty()) {
                        button(g,193,91,!vigil,52,"requiem",true);
                        button(g,247,91,vigil,52,"vigil",true);
                        if(reward.state(player).owned()<64) {
                            action=vigil?21:20;
                            key="seal";
                        } else key="stamp";
                    } else key="sealed";
                    if(over(mx,my,175,112,90,17)) hint=reward.label();
                }
            }
            case 3 -> {
                head="bind";
                body=tag.getBoolean("read")?"recipe":"need";
                if(selected!=null) center(g,text(selected.id),220,92,95,INK);
                key="tie";
                if(tag.getBoolean("read") && selected!=null && StudyMenu.supplies(player.getInventory()))
                    action=30+selected.ordinal();
            }
        }
        center(g,text(head),220,34,102,0x82283c);
        center(g,text(body),220,53,102,INK,86);
        if(page==0 && (memory==null || read)) {
            rune(g,182,88,16-paper);
            rune(g,188,98,13-paper);
        }
        if(page==0 && memory!=null && !read && !burning && soul!=null && over(mx,my,175,112,90,16))
            hint=Component.translatable("desk.noonworld.spend",soul.label());
        if(over(mx,my,168,36,104,96)) {
            if(page==1 && !learned) hint=text(tag.getBoolean("insight")?"studytip":"inspect");
            if(page==3 && tag.getBoolean("read")) hint=text("ingredients");
        }
        if(!key.isEmpty()) button(g,220,112,over(mx,my,175,112,90,16),90,key,action>=0);
        for(int i=0;i<4;i++) {
            int y=156+i*20;
            if(i==page || over(mx,my,10,y,62,17)) button(g,41,y,i==page,62,PAGES[i],true);
            else center(g,text(PAGES[i]),41,y+4,58,0xe9be82);
        }
        for(int i=0;i<9;i++) {
            var s=Soul.values()[i];
            var state=s.state(player);
            int x=248+i%3*22,y=161+i/3*23;
            g.fill(x-1,y-1,x+19,y+19,s==soul?0xffffca6f:state.spent()>0?0xff993c48:0xff543047);
            g.blit(art("soul/"+s.id+(state.sick()>0?"_sick":state.active()>0?"":"_gray")),
                    x,y,18,18,0f,0f,32,32,32,32);
            if(over(mx,my,x,y,19,19)) hint=s.label().copy().append("  "+state.active()+" / "+state.owned());
        }
        int wick=burning?103-remaining*46/500:56;
        g.fill(292,104,306,107,0xffc38544);
        g.fill(295,wick,303,104,0xffefc786);
        g.fill(295,wick,298,103,0xffffedba);
        g.fill(298,wick-5,300,wick,0xff975536);
        if(!menu.attempted() || burning) {
            g.fill(296,wick-10,302,wick-3,0xffff8726);
            g.fill(298,wick-13+(int)(j.now()/4%3),300,wick-4,0xffffe276);
        }
        if(burning) center(g,Component.literal((remaining+19)/20+"s"),299,112,31,0xffdfa4);
        if(menu.getSlot(0).getItem().isEmpty()) {
            g.renderFakeItem(net.minecraft.world.item.Items.BOOK.getDefaultInstance(),13,55);
            g.fill(13,55,29,71,0x990f0e18);
            if(over(mx,my,13,55,16,16)) hint=text("book");
        }
        if(menu.getSlot(1).getItem().isEmpty()) {
            AspectScreen.drawIcon(g,Aspect.WINTER,13,93);
            g.fill(13,93,29,109,0x990f0e18);
            if(over(mx,my,13,93,16,16)) hint=text("aid");
        }
        drawCord(g,j,mx,my);
        long age=j.now()-turn;
        if(age>=0 && age<7) {
            int x=277-(int)age*17;
            g.fillGradient(x-14,31,x,135,0x66ffebc0,0x88845734);
        }
    }

    private void drawCord(GuiGraphics g,Journal j,int mx,int my) {
        var memories=j.memories();
        int count=Math.max(memories.size(),j.capacity());
        int start=160-11*(count-1);
        g.fill(start-20,13,340-start,14,0xffc08e57);
        for(int i=0;i<count;i++) {
            int x=start+i*22;
            g.fill(x-3,10,x+4,17,0xffc39255);
            g.fill(x-2,11,x+3,16,0xff3b263b);
            if(i>=memories.size()) continue;
            var m=memories.get(i);
            g.fill(x-9,4,x+9,22,m==selected?0xffffec97:j.pinned(m)?0xffee5c7c:0xff734664);
            AspectScreen.drawIcon(g,m.aspect,x-8,5);
            long seconds=(j.remaining(m)+19)/20;
            long duration=j.data.getCompound(m.id).getLong("until")-j.data.getCompound(m.id).getLong("start");
            int size=(int)Math.min(16,16*j.remaining(m)/Math.max(1,duration));
            g.fill(x-8,20,x-8+size,21,0xffffcf78);
            if(seconds<60) g.fill(x-8,5,x+8,21,0x88594250);
            if(over(mx,my,x-9,4,18,18)) hint=text(m.id).copy().append(" · ").append(m.aspect.label())
                    .append(" "+m.power+"  "+seconds+"s  ").append(text(j.pinned(m)?"unpin":"pin"));
        }
    }

    @Override protected void renderLabels(GuiGraphics g,int x,int y) {}

    @Override protected void renderBg(GuiGraphics g,float delta,int mx,int my) {
        hint=null;
        var j=new Journal(player);
        if(!j.held(selected)) selected=j.memories().stream()
                .filter(m -> page!=1 || m.aspect==Aspect.WINTER).findFirst().orElse(null);
        g.pose().pushPose();
        g.pose().translate(leftPos,topPos,0);
        drawSpread(g,j,mx-leftPos,my-topPos);
        g.pose().popPose();
    }

    @Override public void render(GuiGraphics g,int x,int y,float delta) {
        renderBackground(g);
        super.render(g,x,y,delta);
        if(hint!=null) {
            // Keep page instructions below the text and the action button.
            int anchorY=over(x-leftPos,y-topPos,168,36,104,96)?topPos+145:y;
            g.renderTooltip(font,font.split(hint,Math.min(210,width-24)),x,anchorY);
        } else renderTooltip(g,x,y);
    }

    private void send(int id) {
        if(minecraft!=null && minecraft.gameMode!=null && menu.getCarried().isEmpty())
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId,id);
    }

    @Override public boolean mouseClicked(double mouseX,double mouseY,int button) {
        int x=(int)mouseX-leftPos,y=(int)mouseY-topPos;
        var j=new Journal(player);
        if(y<=23) {
            var memories=j.memories();
            int start=160-11*(Math.max(memories.size(),j.capacity())-1);
            for(int i=0;i<memories.size();i++) if(over(x,y,start+i*22-9,4,18,18)) {
                var m=memories.get(i);
                if(button==1) send(40+m.ordinal());
                else selected=m;
                return true;
            }
        }
        if(button==0) {
            for(int i=0;i<4;i++) if(over(x,y,10,156+i*20,62,17)) {
                page=i;
                action=-1;
                turn=j.now();
                return true;
            }
            for(int i=0;i<9;i++) if(over(x,y,248+i%3*22,161+i/3*23,19,19)) {
                var s=Soul.values()[i];
                if(s.state(player).active()>0) soul=s;
                return true;
            }
            if(page==2 && (over(x,y,167,91,52,16) || over(x,y,221,91,52,16))) {
                vigil=x>=220;
                action=-1;
                return true;
            }
            if(over(x,y,175,112,90,16) && action>=0) {
                send(action);
                turn=j.now();
                action=-1;
                return true;
            }
        }
        return super.mouseClicked(mouseX,mouseY,button);
    }
}
