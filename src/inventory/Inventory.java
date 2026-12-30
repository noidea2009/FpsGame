package inventory;

import item.Item;

import java.util.Arrays;
import java.util.Objects;

/**
 * Fixed-index item slots with an expandable capacity. An empty slot is null.
 */
public final class Inventory {

    private final int maxCapacity;
    private ItemStack[] slots;
    private int occupied;

    /**
     * Constructs an empty inventory.
     *
     * @param capacity    starting slot count; must be positive
     * @param maxCapacity largest slot count reachable by expansion
     * @throws IllegalArgumentException if the capacities are out of range
     */
    public Inventory(int capacity, int maxCapacity) {
        if (capacity <= 0 || maxCapacity < capacity) {
            throw new IllegalArgumentException("Invalid inventory capacity.");
        }
        this.slots = new ItemStack[capacity];
        this.maxCapacity = maxCapacity;
    }

    /**
     * Returns the slot count.
     *
     * @return number of slots
     */
    public int capacity() {
        return slots.length;
    }

    /**
     * Returns the number of slots holding an item.
     *
     * @return occupied slot count
     */
    public int occupiedSlots() {
        return occupied;
    }

    /**
     * Reports whether every slot is occupied. A full inventory can still
     * accept units for a partial stack.
     *
     * @return true if no slot is empty
     */
    public boolean isFull() {
        return occupied == slots.length;
    }

    /**
     * Returns the contents of a slot.
     *
     * @param slot slot index
     * @return the stack, or null if the slot is empty
     * @throws IndexOutOfBoundsException if the index is invalid
     */
    public ItemStack get(int slot) {
        return slots[slot];
    }

    /**
     * Reports whether one unit of an item fits.
     *
     * @param item item to test
     * @return true if a partial stack or an empty slot is available
     */
    public boolean canAdd(Item item) {
        return findSlot(item) >= 0;
    }

    /**
     * Adds one unit, filling a matching partial stack before an empty slot.
     *
     * @param item item to add
     * @return false if there is no room
     */
    public boolean add(Item item) {
        int slot = findSlot(item);
        if (slot < 0) {
            return false;
        }
        if (slots[slot] == null) {
            slots[slot] = new ItemStack(item, 1);
            occupied++;
        } else {
            slots[slot] = new ItemStack(item, slots[slot].quantity() + 1);
        }
        return true;
    }

    /**
     * Removes one unit from a slot.
     *
     * @param slot slot index
     * @return the removed item, or null if the slot is empty
     */
    public Item removeOne(int slot) {
        ItemStack stack = slots[slot];
        if (stack == null) {
            return null;
        }
        setQuantity(slot, stack.item(), stack.quantity() - 1);
        return stack.item();
    }

    /**
     * Moves a stack to another slot. Matching partial stacks merge; otherwise
     * the two slots swap.
     *
     * @param from source slot index
     * @param to   destination slot index
     * @return false if the source is empty or equals the destination
     */
    public boolean move(int from, int to) {
        Objects.checkIndex(to, slots.length);
        ItemStack source = slots[from];
        if (from == to || source == null) {
            return false;
        }
        ItemStack target = slots[to];
        if (target != null && target.item().equals(source.item())
                && target.quantity() < target.item().maxStack()) {
            int moved = Math.min(source.quantity(), target.item().maxStack() - target.quantity());
            setQuantity(to, target.item(), target.quantity() + moved);
            setQuantity(from, source.item(), source.quantity() - moved);
        } else {
            slots[to] = source;
            slots[from] = target;
        }
        return true;
    }

    /**
     * Reports whether more slots can be added.
     *
     * @return true below the maximum capacity
     */
    public boolean canExpand() {
        return slots.length < maxCapacity;
    }

    /**
     * Adds empty slots, limited by the maximum capacity.
     *
     * @param extra number of slots to add; must be positive
     * @throws IllegalArgumentException if extra is not positive
     */
    public void expand(int extra) {
        if (extra <= 0) {
            throw new IllegalArgumentException("Expansion must be positive.");
        }
        slots = Arrays.copyOf(slots, Math.min(maxCapacity, slots.length + extra));
    }

    /**
     * Finds the slot that receives the next unit of an item.
     *
     * @param item item to place
     * @return slot index, or -1 if there is no room
     */
    private int findSlot(Item item) {
        int empty = -1;
        for (int i = 0; i < slots.length; i++) {
            ItemStack stack = slots[i];
            if (stack == null) {
                if (empty < 0) {
                    empty = i;
                }
            } else if (stack.quantity() < item.maxStack() && stack.item().equals(item)) {
                return i;
            }
        }
        return empty;
    }

    /**
     * Rewrites the quantity of an occupied slot, emptying it at zero.
     *
     * @param slot     occupied slot index
     * @param item     item held
     * @param quantity new quantity
     */
    private void setQuantity(int slot, Item item, int quantity) {
        if (quantity == 0) {
            slots[slot] = null;
            occupied--;
        } else {
            slots[slot] = new ItemStack(item, quantity);
        }
    }
}
