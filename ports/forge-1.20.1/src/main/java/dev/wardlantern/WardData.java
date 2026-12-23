package dev.wardlantern;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
/** Legacy persistent NBT adapter. No loader-specific registration necessary. */
final class WardData {
    record Key<T extends Number>(String name,T defaultValue) {}
    private static CompoundTag read(ItemStack stack) { return stack.getTagElement("wardlantern"); }
    static boolean has(ItemStack stack, Key<?> key) {
        var tag=read(stack);
        return tag!=null && tag.contains(key.name(),Tag.TAG_ANY_NUMERIC);
    }
    @SuppressWarnings("unchecked")
    static <T extends Number>T get(ItemStack stack,Key<T> key,T fallback) {
        var tag=read(stack);
        if(tag==null || !tag.contains(key.name(),Tag.TAG_ANY_NUMERIC)) return fallback;
        Object result=key.defaultValue() instanceof Long ? (Object)Long.valueOf(tag.getLong(key.name())) : Integer.valueOf(tag.getInt(key.name()));
        return (T)result;
    }
    static <T extends Number>void set(ItemStack stack,Key<T> key,T value) {
        var tag=stack.getOrCreateTagElement("wardlantern");
        if(value instanceof Long)tag.putLong(key.name(),value.longValue());
        else tag.putInt(key.name(),value.intValue());
    }
    static void remove(ItemStack stack,Key<?> key) {
        var tag=read(stack);
        if(tag==null)return;
        tag.remove(key.name());
        if(tag.isEmpty()){
            var root=stack.getTag();
            if(root!=null){root.remove("wardlantern");if(root.isEmpty())stack.setTag(null);}
        }
    }
}
