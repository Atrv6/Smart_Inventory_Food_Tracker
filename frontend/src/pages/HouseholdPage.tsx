import { Check, Copy, Crown, LogOut, Pencil, RefreshCw, Shield, Trash2, UserMinus, Users } from 'lucide-react';
import { useState, type FormEvent } from 'react';
import { toast } from 'sonner';
import { Badge, Button, Card, CardHeader, ConfirmDialog, ErrorState, Field, Input, Modal, PageHeader, Skeleton, Toggle } from '../components/ui';
import { useAuth } from '../lib/auth';
import { formatDate, initials, ROLES } from '../lib/format';
import { useActiveHousehold, useHouseholdMutations, useHouseholds } from '../lib/queries';
import type { HouseholdMember } from '../lib/types';

type Pending =
  | { kind: 'remove' | 'transfer' | 'promote' | 'demote'; member: HouseholdMember }
  | { kind: 'leave' | 'delete' }
  | null;

export default function HouseholdPage() {
  const { user } = useAuth();
  const active = useActiveHousehold();
  const all = useHouseholds();
  const m = useHouseholdMutations();
  const [copied, setCopied] = useState(false);
  const [pending, setPending] = useState<Pending>(null);
  const [editOpen, setEditOpen] = useState(false);
  const [edit, setEdit] = useState({ name: '', description: '' });
  const [createForm, setCreateForm] = useState({ name: '', description: '' });
  const [code, setCode] = useState('');

  const h = active.data;
  const isAdmin = h?.role === 'OWNER' || h?.role === 'ADMIN';
  const isOwner = h?.role === 'OWNER';

  const run = async (fn: () => Promise<unknown>, success: string) => {
    try {
      await fn();
      toast.success(success);
      setPending(null);
    } catch (e) {
      toast.error(e instanceof Error ? e.message : 'Something went wrong');
    }
  };

  const copyCode = async () => {
    if (!h?.inviteCode) return;
    try {
      await navigator.clipboard.writeText(h.inviteCode);
      setCopied(true);
      setTimeout(() => setCopied(false), 1500);
    } catch {
      toast.info(`Invite code: ${h.inviteCode}`);
    }
  };

  const create = (e: FormEvent) => {
    e.preventDefault();
    void run(() => m.create.mutateAsync({ name: createForm.name.trim(), description: createForm.description.trim() || undefined }), `Created ${createForm.name.trim()}`).then(() =>
      setCreateForm({ name: '', description: '' }),
    );
  };

  const join = (e: FormEvent) => {
    e.preventDefault();
    void run(async () => {
      const d = await m.join.mutateAsync(code.trim());
      toast.message(`Welcome to ${d.name}!`);
    }, 'Joined household').then(() => setCode(''));
  };

  if (active.isError) return <ErrorState error={active.error} onRetry={() => active.refetch()} />;

  return (
    <div>
      <PageHeader title="Household" description="Everyone in a household shares one pantry, shopping list and waste log. Nutrition stays personal." />

      {!h ? (
        <Skeleton className="h-72" />
      ) : (
        <div className="grid gap-6 lg:grid-cols-3">
          <div className="space-y-6 lg:col-span-2">
            <Card>
              <div className="flex flex-col gap-4 p-5 sm:flex-row sm:items-start sm:justify-between">
                <div>
                  <div className="flex items-center gap-2">
                    <h2 className="text-xl font-semibold">{h.name}</h2>
                    <Badge tone="green">Active</Badge>
                  </div>
                  {h.description && <p className="mt-1 text-sm text-stone-500">{h.description}</p>}
                  <p className="mt-1 text-xs text-stone-400">
                    Created {formatDate(h.createdAt.slice(0, 10), { month: 'long', day: 'numeric', year: 'numeric' })} · you are {ROLES[h.role].toLowerCase()}
                  </p>
                </div>
                {isAdmin && (
                  <Button
                    variant="secondary"
                    size="sm"
                    onClick={() => {
                      setEdit({ name: h.name, description: h.description ?? '' });
                      setEditOpen(true);
                    }}
                  >
                    <Pencil className="h-3.5 w-3.5" /> Edit
                  </Button>
                )}
              </div>

              {h.inviteCode && (
                <div className="mx-5 mb-5 rounded-2xl bg-gradient-to-br from-brand-50 to-emerald-50 p-4 dark:from-brand-500/10 dark:to-emerald-500/5">
                  <p className="text-sm font-medium text-brand-900 dark:text-brand-200">Invite people</p>
                  <p className="text-xs text-brand-800/70 dark:text-brand-300/70">Share this code. They enter it under “Join a household”.</p>
                  <div className="mt-3 flex flex-wrap items-center gap-2">
                    <code className="rounded-xl bg-white px-4 py-2 font-mono text-xl font-semibold tracking-[0.3em] text-brand-800 shadow-sm dark:bg-stone-900 dark:text-brand-300">
                      {h.inviteCode}
                    </code>
                    <Button variant="secondary" size="sm" onClick={copyCode}>
                      {copied ? <Check className="h-3.5 w-3.5" /> : <Copy className="h-3.5 w-3.5" />} {copied ? 'Copied' : 'Copy'}
                    </Button>
                    <Button variant="ghost" size="sm" loading={m.regenerateCode.isPending} onClick={() => run(() => m.regenerateCode.mutateAsync(h.id), 'New invite code created. The old one no longer works.')}>
                      <RefreshCw className="h-3.5 w-3.5" /> New code
                    </Button>
                  </div>
                </div>
              )}

              {isAdmin && (
                <div className="border-t border-stone-100 px-5 py-4 dark:border-stone-800">
                  <Toggle
                    checked={h.membersCanDelete}
                    onChange={(v) => run(() => m.update.mutateAsync({ id: h.id, membersCanDelete: v }), v ? 'Members can now remove items' : 'Only admins can remove items now')}
                    label="Members can remove items"
                    description="When off, only the owner and admins can throw out or delete pantry items."
                  />
                </div>
              )}
            </Card>

            <Card>
              <CardHeader title={`Members · ${h.members.length}`} />
              <ul className="divide-y divide-stone-100 px-2 pb-2 dark:divide-stone-800">
                {h.members.map((mem) => {
                  const me = mem.userId === user?.id;
                  const canManage = isAdmin && !me && mem.role !== 'OWNER' && (isOwner || mem.role !== 'ADMIN');
                  return (
                    <li key={mem.userId} className="flex flex-wrap items-center gap-3 px-3 py-3">
                      <span className="grid h-10 w-10 place-items-center rounded-full bg-stone-100 text-sm font-semibold text-stone-700 dark:bg-stone-800 dark:text-stone-200">
                        {initials(mem.name)}
                      </span>
                      <div className="min-w-0 flex-1">
                        <p className="truncate font-medium">
                          {mem.name} {me && <span className="text-xs font-normal text-stone-400">(you)</span>}
                        </p>
                        <p className="truncate text-xs text-stone-500">{mem.email}</p>
                      </div>
                      <Badge tone={mem.role === 'OWNER' ? 'violet' : mem.role === 'ADMIN' ? 'blue' : 'neutral'}>
                        {mem.role === 'OWNER' ? <Crown className="h-3 w-3" /> : mem.role === 'ADMIN' ? <Shield className="h-3 w-3" /> : null}
                        {ROLES[mem.role]}
                      </Badge>
                      {canManage && (
                        <div className="flex gap-1">
                          {mem.role === 'MEMBER' ? (
                            <Button variant="ghost" size="sm" onClick={() => setPending({ kind: 'promote', member: mem })}>
                              Make admin
                            </Button>
                          ) : (
                            <Button variant="ghost" size="sm" onClick={() => setPending({ kind: 'demote', member: mem })}>
                              Make member
                            </Button>
                          )}
                          {isOwner && (
                            <Button variant="ghost" size="icon" onClick={() => setPending({ kind: 'transfer', member: mem })} aria-label={`Make ${mem.name} the owner`} title="Transfer ownership">
                              <Crown className="h-4 w-4" />
                            </Button>
                          )}
                          <Button variant="ghost" size="icon" onClick={() => setPending({ kind: 'remove', member: mem })} aria-label={`Remove ${mem.name}`} title="Remove">
                            <UserMinus className="h-4 w-4" />
                          </Button>
                        </div>
                      )}
                    </li>
                  );
                })}
              </ul>
            </Card>

            <Card className="border-rose-200 dark:border-rose-900/50">
              <CardHeader title="Danger zone" />
              <div className="flex flex-col gap-3 px-5 pb-5 sm:flex-row">
                {!(isOwner && h.members.length > 1) && (
                  <Button variant="secondary" onClick={() => setPending({ kind: 'leave' })}>
                    <LogOut className="h-4 w-4" /> Leave household
                  </Button>
                )}
                {isOwner && (
                  <Button variant="danger" onClick={() => setPending({ kind: 'delete' })}>
                    <Trash2 className="h-4 w-4" /> Delete household
                  </Button>
                )}
              </div>
              {isOwner && h.members.length > 1 && (
                <p className="px-5 pb-5 text-xs text-stone-500">To leave, first make someone else the owner (crown icon next to their name).</p>
              )}
            </Card>
          </div>

          <div className="space-y-6">
            <Card>
              <CardHeader title="Your households" />
              <ul className="px-3 pb-3">
                {all.data?.map((x) => (
                  <li key={x.id} className="flex items-center gap-3 rounded-xl px-2 py-2">
                    <span className="grid h-9 w-9 place-items-center rounded-xl bg-brand-50 text-brand-700 dark:bg-brand-500/10 dark:text-brand-300">
                      <Users className="h-4 w-4" />
                    </span>
                    <span className="min-w-0 flex-1">
                      <span className="block truncate text-sm font-medium">{x.name}</span>
                      <span className="text-xs text-stone-500">
                        {x.memberCount} {x.memberCount === 1 ? 'member' : 'members'} · {ROLES[x.role]}
                      </span>
                    </span>
                    {x.active ? (
                      <Badge tone="green">Active</Badge>
                    ) : (
                      <Button size="sm" variant="secondary" onClick={() => run(() => m.activate.mutateAsync(x.id), `Switched to ${x.name}`)}>
                        Switch
                      </Button>
                    )}
                  </li>
                ))}
              </ul>
            </Card>

            <Card className="p-5">
              <h3 className="font-semibold">Join a household</h3>
              <form onSubmit={join} className="mt-3 flex gap-2">
                <Input value={code} onChange={(e) => setCode(e.target.value.toUpperCase())} placeholder="INVITE CODE" className="font-mono tracking-widest uppercase" maxLength={12} aria-label="Invite code" />
                <Button type="submit" loading={m.join.isPending} disabled={code.trim().length < 4}>
                  Join
                </Button>
              </form>
            </Card>

            <Card className="p-5">
              <h3 className="font-semibold">Create a household</h3>
              <p className="mt-1 text-xs text-stone-500">For a second home, an office kitchen, or a shared flat.</p>
              <form onSubmit={create} className="mt-3 space-y-3">
                <Input value={createForm.name} onChange={(e) => setCreateForm({ ...createForm, name: e.target.value })} placeholder="Name, e.g. Beach house" maxLength={60} aria-label="Household name" />
                <Input value={createForm.description} onChange={(e) => setCreateForm({ ...createForm, description: e.target.value })} placeholder="Description (optional)" maxLength={240} aria-label="Description" />
                <Button type="submit" className="w-full" loading={m.create.isPending} disabled={createForm.name.trim().length < 2}>
                  Create & switch to it
                </Button>
              </form>
            </Card>
          </div>
        </div>
      )}

      {h && (
        <Modal
          open={editOpen}
          onClose={() => setEditOpen(false)}
          title="Edit household"
          size="sm"
          footer={
            <>
              <Button variant="secondary" onClick={() => setEditOpen(false)}>
                Cancel
              </Button>
              <Button
                loading={m.update.isPending}
                disabled={edit.name.trim().length < 2}
                onClick={() => run(() => m.update.mutateAsync({ id: h.id, name: edit.name.trim(), description: edit.description }), 'Household updated').then(() => setEditOpen(false))}
              >
                Save
              </Button>
            </>
          }
        >
          <div className="space-y-4">
            <Field label="Name">{(id) => <Input id={id} value={edit.name} maxLength={60} onChange={(e) => setEdit({ ...edit, name: e.target.value })} />}</Field>
            <Field label="Description">{(id) => <Input id={id} value={edit.description} maxLength={240} onChange={(e) => setEdit({ ...edit, description: e.target.value })} />}</Field>
          </div>
        </Modal>
      )}

      {h && pending && (
        <ConfirmDialog
          open
          onClose={() => setPending(null)}
          danger={pending.kind === 'remove' || pending.kind === 'delete' || pending.kind === 'leave'}
          loading={m.removeMember.isPending || m.transfer.isPending || m.changeRole.isPending || m.leave.isPending || m.remove.isPending}
          {...(pending.kind === 'remove'
            ? {
                title: `Remove ${pending.member.name}?`,
                description: 'They lose access to this household. Their own data and other households are not affected.',
                confirmLabel: 'Remove',
                onConfirm: () => run(() => m.removeMember.mutateAsync({ id: h.id, userId: pending.member.userId }), `${pending.member.name} was removed`),
              }
            : pending.kind === 'transfer'
              ? {
                  title: `Make ${pending.member.name} the owner?`,
                  description: 'You will become an admin. Only the owner can delete the household or transfer ownership.',
                  confirmLabel: 'Transfer ownership',
                  onConfirm: () => run(() => m.transfer.mutateAsync({ id: h.id, userId: pending.member.userId }), `${pending.member.name} is now the owner`),
                }
              : pending.kind === 'promote' || pending.kind === 'demote'
                ? {
                    title: pending.kind === 'promote' ? `Make ${pending.member.name} an admin?` : `Make ${pending.member.name} a regular member?`,
                    description: pending.kind === 'promote' ? 'Admins can invite people, manage members and change household settings.' : undefined,
                    confirmLabel: 'Confirm',
                    onConfirm: () =>
                      run(() => m.changeRole.mutateAsync({ id: h.id, userId: pending.member.userId, role: pending.kind === 'promote' ? 'ADMIN' : 'MEMBER' }), 'Role updated'),
                  }
                : pending.kind === 'leave'
                  ? {
                      title: `Leave ${h.name}?`,
                      description:
                        h.members.length === 1
                          ? 'You are the only member, so the household and all its data will be deleted.'
                          : "You'll lose access to its pantry and shopping list. You can rejoin with an invite code.",
                      confirmLabel: 'Leave',
                      onConfirm: () => run(() => m.leave.mutateAsync(h.id), `You left ${h.name}`),
                    }
                  : {
                      title: `Delete ${h.name}?`,
                      description: 'This permanently deletes its pantry, shopping list and waste history for every member. This cannot be undone.',
                      confirmLabel: 'Delete forever',
                      onConfirm: () => run(() => m.remove.mutateAsync(h.id), `${h.name} was deleted`),
                    })}
        />
      )}
    </div>
  );
}
