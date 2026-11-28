package dev.kagune.common;

import dev.kagune.net.Sync;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

/** «Паразит»: при употреблении выдаёт случайный тип кагуне (по 25%). */
public class ParasiteItem extends Item {
    public ParasiteItem() { super(new Item.Properties().stacksTo(16).rarity(Rarity.EPIC)); }

    @Override public UseAnim getUseAnimation(ItemStack s) { return UseAnim.EAT; }
    @Override public int getUseDuration(ItemStack s) { return 32; }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return ItemUtils.startUsingInstantly(level, player, hand);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!level.isClientSide && entity instanceof ServerPlayer p) {
            KaguneType type = KaguneType.byIndex(level.random.nextInt(4));
            PlayerData.setType(p, type);
            PlayerData.setCrawl(p, false);
            Sync.broadcast(p);
            p.displayClientMessage(Component.translatable("message.kagune.got", Component.translatable("kagune.type." + type.id)), false);
        }
        if (!(entity instanceof Player pl && pl.getAbilities().instabuild)) stack.shrink(1);
        return stack;
    }
}
