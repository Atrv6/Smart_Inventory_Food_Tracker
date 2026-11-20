import { useMutation, useQuery, useQueryClient, type QueryClient } from '@tanstack/react-query';
import { api, qs } from './api';
import type {
  AddEntryResult,
  Alerts,
  Classification,
  Dashboard,
  DayView,
  ExpiryStatus,
  FoodCategory,
  HouseholdDetail,
  HouseholdRole,
  HouseholdSummary,
  ItemChangeResult,
  MealType,
  NutritionHistory,
  PantryItem,
  PantryItemInput,
  PantrySummary,
  Profile,
  QuantityUnit,
  RecipeIdea,
  RecipeSuggestions,
  SavedRecipe,
  ShoppingItem,
  ShoppingItemInput,
  ShoppingSuggestion,
  StorageLocation,
  WasteAnalytics,
  WasteEntry,
  WasteReason,
} from './types';

export const keys = {
  me: ['me'] as const,
  dashboard: ['dashboard'] as const,
  pantry: ['pantry'] as const,
  shopping: ['shopping'] as const,
  waste: ['waste'] as const,
  nutrition: ['nutrition'] as const,
  recipes: ['recipes'] as const,
  households: ['households'] as const,
  ai: ['ai'] as const,
};

/** Everything that depends on the active household. */
function invalidateHouseholdData(qc: QueryClient) {
  for (const k of [keys.dashboard, keys.pantry, keys.shopping, keys.waste, keys.recipes]) {
    void qc.invalidateQueries({ queryKey: k });
  }
}

// ------------------------------------------------------------------ profile & households

export const useMe = (enabled = true) =>
  useQuery({ queryKey: keys.me, queryFn: () => api.get<Profile>('/me'), enabled, staleTime: 60_000 });

export function useUpdateProfile() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (body: Partial<Pick<Profile, 'name' | 'dailyCalorieGoal' | 'dailyWaterGoalMl' | 'expiryWarningDays'>>) =>
      api.patch<Profile>('/me', body),
    onSuccess: (p) => {
      qc.setQueryData(keys.me, p);
      invalidateHouseholdData(qc);
      void qc.invalidateQueries({ queryKey: keys.nutrition });
    },
  });
}

export const useChangePassword = () =>
  useMutation({
    mutationFn: (body: { currentPassword: string; newPassword: string }) => api.post<void>('/me/password', body),
  });

export const useDashboard = () =>
  useQuery({ queryKey: keys.dashboard, queryFn: () => api.get<Dashboard>('/dashboard') });

export const useHouseholds = () =>
  useQuery({ queryKey: [...keys.households, 'list'], queryFn: () => api.get<HouseholdSummary[]>('/households') });

export const useActiveHousehold = () =>
  useQuery({ queryKey: [...keys.households, 'active'], queryFn: () => api.get<HouseholdDetail>('/households/active') });

export function useHouseholdMutations() {
  const qc = useQueryClient();
  const refresh = () => {
    void qc.invalidateQueries({ queryKey: keys.households });
    void qc.invalidateQueries({ queryKey: keys.me });
  };
  const switched = () => {
    refresh();
    invalidateHouseholdData(qc);
  };
  return {
    create: useMutation({
      mutationFn: (b: { name: string; description?: string }) => api.post<HouseholdDetail>('/households', b),
      onSuccess: switched,
    }),
    join: useMutation({
      mutationFn: (inviteCode: string) => api.post<HouseholdDetail>('/households/join', { inviteCode }),
      onSuccess: switched,
    }),
    activate: useMutation({
      mutationFn: (id: string) => api.post<void>(`/households/${id}/activate`),
      onSuccess: switched,
    }),
    update: useMutation({
      mutationFn: ({ id, ...b }: { id: string; name?: string; description?: string; membersCanDelete?: boolean }) =>
        api.patch<HouseholdDetail>(`/households/${id}`, b),
      onSuccess: refresh,
    }),
    regenerateCode: useMutation({
      mutationFn: (id: string) => api.post<{ inviteCode: string }>(`/households/${id}/invite-code`),
      onSuccess: refresh,
    }),
    changeRole: useMutation({
      mutationFn: ({ id, userId, role }: { id: string; userId: string; role: HouseholdRole }) =>
        api.patch<void>(`/households/${id}/members/${userId}`, { role }),
      onSuccess: refresh,
    }),
    transfer: useMutation({
      mutationFn: ({ id, userId }: { id: string; userId: string }) =>
        api.post<void>(`/households/${id}/transfer-ownership`, { userId }),
      onSuccess: refresh,
    }),
    removeMember: useMutation({
      mutationFn: ({ id, userId }: { id: string; userId: string }) =>
        api.del<void>(`/households/${id}/members/${userId}`),
      onSuccess: refresh,
    }),
    leave: useMutation({ mutationFn: (id: string) => api.post<void>(`/households/${id}/leave`), onSuccess: switched }),
    remove: useMutation({ mutationFn: (id: string) => api.del<void>(`/households/${id}`), onSuccess: switched }),
  };
}

// ------------------------------------------------------------------ pantry

export interface PantryFilters {
  search?: string;
  category?: FoodCategory | 'ALL';
  location?: StorageLocation | 'ALL';
  status?: ExpiryStatus | 'ALL';
  sort?: 'EXPIRY' | 'NAME' | 'NEWEST' | 'QUANTITY';
}

export const usePantry = (f: PantryFilters = {}) =>
  useQuery({
    queryKey: [...keys.pantry, 'list', f],
    queryFn: () => api.get<PantryItem[]>(`/pantry${qs({ ...f })}`),
    placeholderData: (prev) => prev,
  });

export const usePantrySummary = () =>
  useQuery({ queryKey: [...keys.pantry, 'summary'], queryFn: () => api.get<PantrySummary>('/pantry/summary') });

export const useAlerts = (enabled = true) =>
  useQuery({
    queryKey: [...keys.pantry, 'alerts'],
    queryFn: () => api.get<Alerts>('/pantry/alerts'),
    enabled,
    refetchInterval: 5 * 60_000,
  });

export function usePantryMutations() {
  const qc = useQueryClient();
  const done = () => {
    invalidateHouseholdData(qc);
    void qc.invalidateQueries({ queryKey: keys.nutrition });
  };
  return {
    create: useMutation({ mutationFn: (b: PantryItemInput) => api.post<PantryItem>('/pantry', b), onSuccess: done }),
    update: useMutation({
      mutationFn: ({ id, ...b }: PantryItemInput & { id: string }) => api.put<PantryItem>(`/pantry/${id}`, b),
      onSuccess: done,
    }),
    consume: useMutation({
      mutationFn: ({ id, quantity }: { id: string; quantity: number }) =>
        api.post<ItemChangeResult>(`/pantry/${id}/consume`, { quantity }),
      onSuccess: done,
    }),
    discard: useMutation({
      mutationFn: ({ id, ...b }: { id: string; reason: WasteReason; quantity?: number; estimatedValue?: number }) =>
        api.post<ItemChangeResult>(`/pantry/${id}/discard`, b),
      onSuccess: done,
    }),
    remove: useMutation({ mutationFn: (id: string) => api.del<void>(`/pantry/${id}`), onSuccess: done }),
    bulk: useMutation({
      mutationFn: (b: { ids: string[]; action: 'CONSUME' | 'DISCARD' | 'DELETE'; reason?: WasteReason }) =>
        api.post<{ affected: number }>('/pantry/bulk', b),
      onSuccess: done,
    }),
    addToShopping: useMutation({
      mutationFn: (id: string) => api.post<{ added: boolean }>(`/pantry/${id}/add-to-shopping`),
      onSuccess: done,
    }),
  };
}

export const classify = (name: string) => api.post<Classification>('/ai/classify', { name });

export const useAiStatus = () =>
  useQuery({
    queryKey: [...keys.ai, 'status'],
    queryFn: () => api.get<{ llmEnabled: boolean; model: string | null }>('/ai/status'),
    staleTime: Infinity,
  });

// ------------------------------------------------------------------ shopping

export const useShopping = () =>
  useQuery({ queryKey: [...keys.shopping, 'list'], queryFn: () => api.get<ShoppingItem[]>('/shopping') });

export const useShoppingSuggestions = () =>
  useQuery({
    queryKey: [...keys.shopping, 'suggestions'],
    queryFn: () => api.get<ShoppingSuggestion[]>('/shopping/suggestions'),
  });

export function useShoppingMutations() {
  const qc = useQueryClient();
  const done = () => invalidateHouseholdData(qc);
  return {
    create: useMutation({ mutationFn: (b: ShoppingItemInput) => api.post<ShoppingItem>('/shopping', b), onSuccess: done }),
    update: useMutation({
      mutationFn: ({ id, ...b }: ShoppingItemInput & { id: string }) => api.put<ShoppingItem>(`/shopping/${id}`, b),
      onSuccess: done,
    }),
    toggle: useMutation({
      mutationFn: ({ id, purchased }: { id: string; purchased: boolean }) =>
        purchased ? api.post<ShoppingItem>(`/shopping/${id}/purchased`) : api.del<ShoppingItem>(`/shopping/${id}/purchased`),
      onMutate: async ({ id, purchased }) => {
        const key = [...keys.shopping, 'list'];
        await qc.cancelQueries({ queryKey: key });
        const prev = qc.getQueryData<ShoppingItem[]>(key);
        qc.setQueryData<ShoppingItem[]>(key, (old) => old?.map((i) => (i.id === id ? { ...i, purchased } : i)));
        return { prev };
      },
      onError: (_e, _v, ctx) => ctx?.prev && qc.setQueryData([...keys.shopping, 'list'], ctx.prev),
      onSettled: done,
    }),
    remove: useMutation({ mutationFn: (id: string) => api.del<void>(`/shopping/${id}`), onSuccess: done }),
    clearPurchased: useMutation({
      mutationFn: () => api.del<{ removed: number }>('/shopping/purchased'),
      onSuccess: done,
    }),
    checkout: useMutation({
      mutationFn: () => api.post<{ moved: number; items: PantryItem[] }>('/shopping/checkout', {}),
      onSuccess: done,
    }),
  };
}

// ------------------------------------------------------------------ waste

export const useWaste = (days: number) =>
  useQuery({ queryKey: [...keys.waste, 'list', days], queryFn: () => api.get<WasteEntry[]>(`/waste?days=${days}`) });

export const useWasteAnalytics = (days: number) =>
  useQuery({
    queryKey: [...keys.waste, 'analytics', days],
    queryFn: () => api.get<WasteAnalytics>(`/waste/analytics?days=${days}`),
    placeholderData: (prev) => prev,
  });

export function useWasteMutations() {
  const qc = useQueryClient();
  const done = () => invalidateHouseholdData(qc);
  return {
    create: useMutation({
      mutationFn: (b: {
        name: string;
        category?: FoodCategory | null;
        quantity: number;
        unit: QuantityUnit;
        reason: WasteReason;
        estimatedValue?: number;
        wastedOn?: string;
      }) => api.post<WasteEntry>('/waste', b),
      onSuccess: done,
    }),
    remove: useMutation({ mutationFn: (id: string) => api.del<void>(`/waste/${id}`), onSuccess: done }),
  };
}

// ------------------------------------------------------------------ nutrition

export const useDay = (date: string) =>
  useQuery({
    queryKey: [...keys.nutrition, 'day', date],
    queryFn: () => api.get<DayView>(`/nutrition/day?date=${date}`),
    placeholderData: (prev) => prev,
  });

export const useNutritionHistory = (days: number) =>
  useQuery({
    queryKey: [...keys.nutrition, 'history', days],
    queryFn: () => api.get<NutritionHistory>(`/nutrition/history?days=${days}`),
  });

export function useNutritionMutations() {
  const qc = useQueryClient();
  const done = (day?: DayView) => {
    if (day) qc.setQueryData([...keys.nutrition, 'day', day.date], day);
    void qc.invalidateQueries({ queryKey: [...keys.nutrition, 'history'] });
    invalidateHouseholdData(qc);
  };
  return {
    addEntry: useMutation({
      mutationFn: (b: {
        date: string;
        mealType: MealType;
        pantryItemId?: string;
        name?: string;
        quantity: number;
        unit?: QuantityUnit;
        calories?: number;
        protein?: number;
        carbs?: number;
        fat?: number;
      }) => api.post<AddEntryResult>('/nutrition/entries', b),
      onSuccess: (r) => done(r.day),
    }),
    addMeal: useMutation({
      mutationFn: (b: { date: string; mealType: MealType; items: { pantryItemId: string; quantity: number }[] }) =>
        api.post<AddEntryResult>('/nutrition/meals', b),
      onSuccess: (r) => done(r.day),
    }),
    deleteEntry: useMutation({
      mutationFn: ({ id, restore }: { id: string; restore: boolean }) =>
        api.del<DayView>(`/nutrition/entries/${id}?restore=${restore}`),
      onSuccess: (d) => done(d),
    }),
    updateDay: useMutation({
      mutationFn: (b: { date: string; waterMl?: number; notes?: string }) => api.put<DayView>('/nutrition/day', b),
      onSuccess: (d) => {
        qc.setQueryData([...keys.nutrition, 'day', d.date], d);
        void qc.invalidateQueries({ queryKey: [...keys.nutrition, 'history'] });
        void qc.invalidateQueries({ queryKey: keys.dashboard });
      },
    }),
  };
}

// ------------------------------------------------------------------ recipes

export const useRecipeSuggestions = () =>
  useQuery({
    queryKey: [...keys.recipes, 'suggestions'],
    queryFn: () => api.get<RecipeSuggestions>('/recipes/suggestions'),
    staleTime: 10 * 60_000,
  });

export const useSavedRecipes = () =>
  useQuery({ queryKey: [...keys.recipes, 'saved'], queryFn: () => api.get<SavedRecipe[]>('/recipes/saved') });

export function useRecipeMutations() {
  const qc = useQueryClient();
  const done = () => void qc.invalidateQueries({ queryKey: [...keys.recipes, 'saved'] });
  return {
    refresh: useMutation({
      mutationFn: () => api.get<RecipeSuggestions>('/recipes/suggestions?refresh=true'),
      onSuccess: (r) => qc.setQueryData([...keys.recipes, 'suggestions'], r),
    }),
    save: useMutation({
      mutationFn: (r: RecipeIdea) =>
        api.post<SavedRecipe>('/recipes/saved', {
          title: r.title,
          description: r.description || null,
          minutes: r.minutes,
          ingredients: r.ingredients,
          instructions: r.instructions,
        }),
      onSuccess: done,
    }),
    favorite: useMutation({
      mutationFn: ({ id, favorite }: { id: string; favorite: boolean }) =>
        favorite ? api.put<SavedRecipe>(`/recipes/saved/${id}/favorite`) : api.del<SavedRecipe>(`/recipes/saved/${id}/favorite`),
      onSuccess: done,
    }),
    remove: useMutation({ mutationFn: (id: string) => api.del<void>(`/recipes/saved/${id}`), onSuccess: done }),
  };
}
