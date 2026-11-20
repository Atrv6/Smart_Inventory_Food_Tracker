import { Monitor, Moon, Sun } from 'lucide-react';
import { useState, type FormEvent } from 'react';
import { toast } from 'sonner';
import { Badge, Button, Card, CardHeader, Field, Input, PageHeader, Segmented, Select } from '../components/ui';
import { ApiError } from '../lib/api';
import { useAuth } from '../lib/auth';
import { formatMoney, getCurrency, setCurrency } from '../lib/format';
import { useAiStatus, useChangePassword, useUpdateProfile } from '../lib/queries';
import { useTheme, type Theme } from '../lib/theme';

const CURRENCIES = ['USD', 'EUR', 'GBP', 'INR', 'CAD', 'AUD', 'JPY', 'NZD', 'CHF', 'SGD'];

export default function SettingsPage() {
  const { user } = useAuth();
  const update = useUpdateProfile();
  const password = useChangePassword();
  const ai = useAiStatus();
  const { theme, setTheme } = useTheme();
  const [profile, setProfile] = useState(() => ({
    name: user?.name ?? '',
    dailyCalorieGoal: String(user?.dailyCalorieGoal ?? 2000),
    dailyWaterGoalMl: String(user?.dailyWaterGoalMl ?? 2000),
    expiryWarningDays: String(user?.expiryWarningDays ?? 3),
  }));
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [pw, setPw] = useState({ currentPassword: '', newPassword: '' });
  const [pwErrors, setPwErrors] = useState<Record<string, string>>({});
  const [currency, setCurrencyState] = useState(getCurrency());

  const saveProfile = async (e: FormEvent) => {
    e.preventDefault();
    setErrors({});
    try {
      await update.mutateAsync({
        name: profile.name.trim(),
        dailyCalorieGoal: Number(profile.dailyCalorieGoal),
        dailyWaterGoalMl: Number(profile.dailyWaterGoalMl),
        expiryWarningDays: Number(profile.expiryWarningDays),
      });
      toast.success('Settings saved');
    } catch (err) {
      if (err instanceof ApiError) {
        setErrors(err.fieldErrors);
        toast.error(err.message);
      }
    }
  };

  const savePassword = async (e: FormEvent) => {
    e.preventDefault();
    setPwErrors({});
    try {
      await password.mutateAsync(pw);
      setPw({ currentPassword: '', newPassword: '' });
      toast.success('Password changed');
    } catch (err) {
      if (err instanceof ApiError) {
        setPwErrors(Object.keys(err.fieldErrors).length ? err.fieldErrors : { currentPassword: err.message });
      }
    }
  };

  return (
    <div className="max-w-3xl">
      <PageHeader title="Settings" />

      <div className="space-y-6">
        <Card>
          <CardHeader title="Profile & goals" />
          <form onSubmit={saveProfile} className="grid gap-4 px-5 pb-5 sm:grid-cols-2">
            <Field label="Name" error={errors.name} className="sm:col-span-2">
              {(id) => <Input id={id} value={profile.name} maxLength={60} onChange={(e) => setProfile({ ...profile, name: e.target.value })} />}
            </Field>
            <Field label="Email" hint="Used to sign in.">
              {(id) => <Input id={id} value={user?.email ?? ''} disabled />}
            </Field>
            <Field label="Warn me about expiry" error={errors.expiryWarningDays} hint="Items count as “expiring soon” this many days ahead.">
              {(id) => (
                <Select id={id} value={profile.expiryWarningDays} onChange={(e) => setProfile({ ...profile, expiryWarningDays: e.target.value })}>
                  {[1, 2, 3, 4, 5, 7, 10, 14].map((d) => (
                    <option key={d} value={d}>
                      {d} {d === 1 ? 'day' : 'days'} before
                    </option>
                  ))}
                </Select>
              )}
            </Field>
            <Field label="Daily calorie goal (kcal)" error={errors.dailyCalorieGoal}>
              {(id) => <Input id={id} type="number" min={500} max={10000} step={50} value={profile.dailyCalorieGoal} onChange={(e) => setProfile({ ...profile, dailyCalorieGoal: e.target.value })} />}
            </Field>
            <Field label="Daily water goal (ml)" error={errors.dailyWaterGoalMl}>
              {(id) => <Input id={id} type="number" min={0} max={10000} step={250} value={profile.dailyWaterGoalMl} onChange={(e) => setProfile({ ...profile, dailyWaterGoalMl: e.target.value })} />}
            </Field>
            <div className="sm:col-span-2">
              <Button type="submit" loading={update.isPending}>
                Save changes
              </Button>
            </div>
          </form>
        </Card>

        <Card>
          <CardHeader title="Appearance & region" subtitle="Saved on this device." />
          <div className="grid gap-5 px-5 pb-5 sm:grid-cols-2">
            <div>
              <p className="label">Theme</p>
              <Segmented<Theme>
                value={theme}
                onChange={setTheme}
                options={[
                  { value: 'light', label: <span className="inline-flex items-center gap-1.5"><Sun className="h-4 w-4" /> Light</span> },
                  { value: 'dark', label: <span className="inline-flex items-center gap-1.5"><Moon className="h-4 w-4" /> Dark</span> },
                  { value: 'system', label: <span className="inline-flex items-center gap-1.5"><Monitor className="h-4 w-4" /> Auto</span> },
                ]}
              />
            </div>
            <Field label="Currency for waste costs" hint={`Example: ${formatMoney(12.5)}`}>
              {(id) => (
                <Select
                  id={id}
                  value={currency}
                  onChange={(e) => {
                    setCurrency(e.target.value);
                    setCurrencyState(e.target.value);
                  }}
                >
                  {CURRENCIES.map((c) => (
                    <option key={c} value={c}>
                      {c}
                    </option>
                  ))}
                </Select>
              )}
            </Field>
          </div>
        </Card>

        <Card>
          <CardHeader title="Change password" />
          <form onSubmit={savePassword} className="grid gap-4 px-5 pb-5 sm:grid-cols-2">
            <Field label="Current password" error={pwErrors.currentPassword}>
              {(id) => <Input id={id} type="password" autoComplete="current-password" value={pw.currentPassword} onChange={(e) => setPw({ ...pw, currentPassword: e.target.value })} />}
            </Field>
            <Field label="New password" error={pwErrors.newPassword} hint="At least 8 characters.">
              {(id) => <Input id={id} type="password" autoComplete="new-password" value={pw.newPassword} onChange={(e) => setPw({ ...pw, newPassword: e.target.value })} />}
            </Field>
            <div className="sm:col-span-2">
              <Button type="submit" variant="secondary" loading={password.isPending} disabled={!pw.currentPassword || pw.newPassword.length < 8}>
                Update password
              </Button>
            </div>
          </form>
        </Card>

        <Card className="p-5">
          <div className="flex items-center justify-between gap-4">
            <div>
              <h2 className="font-semibold">Smart features</h2>
              <p className="mt-0.5 text-sm text-stone-500">
                {ai.data?.llmEnabled
                  ? `Using the AI model ${ai.data.model} for smart fill, nutrition estimates and recipes.`
                  : 'Using the built-in food knowledge base. Set GROQ_API_KEY on the server to enable AI.'}
              </p>
            </div>
            <Badge tone={ai.data?.llmEnabled ? 'violet' : 'neutral'}>{ai.data?.llmEnabled ? 'AI on' : 'Built-in'}</Badge>
          </div>
        </Card>
      </div>
    </div>
  );
}
