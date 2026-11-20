import { useState } from 'react';
import { toast } from 'sonner';
import { usePantryMutations } from '../lib/queries';
import type { PantryItem } from '../lib/types';
import { ConsumeModal, DiscardModal, ItemFormModal, type ItemActions } from './pantry';
import { Button, Modal } from './ui';

/** Wires the item dialogs (add/edit, use, toss, delete) so any page can offer the same actions. */
export function usePantryActionDialogs() {
  const [formOpen, setFormOpen] = useState(false);
  const [editing, setEditing] = useState<PantryItem | null>(null);
  const [using, setUsing] = useState<PantryItem | null>(null);
  const [tossing, setTossing] = useState<PantryItem | null>(null);
  const [deleting, setDeleting] = useState<PantryItem | null>(null);
  const { remove, addToShopping } = usePantryMutations();

  const actions: ItemActions = {
    onUse: setUsing,
    onToss: setTossing,
    onDelete: setDeleting,
    onEdit: (i) => {
      setEditing(i);
      setFormOpen(true);
    },
    onRestock: async (i) => {
      try {
        const r = await addToShopping.mutateAsync(i.id);
        if (r.added) toast.success(`Added ${i.name} to the shopping list`);
        else toast.info(`${i.name} is already on the shopping list`);
      } catch (e) {
        toast.error(e instanceof Error ? e.message : 'Could not add');
      }
    },
  };

  const dialogs = (
    <>
      <ItemFormModal open={formOpen} item={editing} onClose={() => setFormOpen(false)} />
      <ConsumeModal item={using} onClose={() => setUsing(null)} />
      <DiscardModal item={tossing} onClose={() => setTossing(null)} />
      <Modal
        open={!!deleting}
        onClose={() => setDeleting(null)}
        title={`Delete ${deleting?.name ?? ''}?`}
        size="sm"
        footer={
          <>
            <Button variant="secondary" onClick={() => setDeleting(null)}>
              Cancel
            </Button>
            <Button
              variant="danger"
              loading={remove.isPending}
              onClick={async () => {
                if (!deleting) return;
                try {
                  await remove.mutateAsync(deleting.id);
                  toast.success(`Deleted ${deleting.name}`);
                  setDeleting(null);
                } catch (e) {
                  toast.error(e instanceof Error ? e.message : 'Could not delete');
                }
              }}
            >
              Delete
            </Button>
          </>
        }
      >
        <p className="text-sm text-stone-600 dark:text-stone-300">
          Use this for items added by mistake. If the food was thrown away, use <b>Toss</b> instead so it counts in your waste
          insights.
        </p>
      </Modal>
    </>
  );

  return {
    actions,
    dialogs,
    openAdd: () => {
      setEditing(null);
      setFormOpen(true);
    },
  };
}
