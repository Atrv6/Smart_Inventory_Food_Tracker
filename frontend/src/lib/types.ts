// Mirrors the Spring Boot DTOs (com.smartpantry.*Dtos).

export type FoodCategory =
  | 'FRUITS' | 'VEGETABLES' | 'DAIRY' | 'MEAT' | 'SEAFOOD' | 'GRAINS' | 'BAKERY' | 'SNACKS'
  | 'BEVERAGES' | 'CONDIMENTS' | 'SPICES' | 'CANNED' | 'FROZEN' | 'OTHER';
export type StorageLocation = 'FRIDGE' | 'FREEZER' | 'PANTRY' | 'CUPBOARD' | 'COUNTER';
export type QuantityUnit =
  | 'UNITS' | 'PACK' | 'BOTTLE' | 'CAN' | 'BOX' | 'G' | 'KG' | 'OZ' | 'LB' | 'ML' | 'L' | 'CUPS' | 'TBSP' | 'TSP';
export type ExpiryStatus = 'FRESH' | 'EXPIRING' | 'EXPIRED';
export type HouseholdRole = 'OWNER' | 'ADMIN' | 'MEMBER';
export type WasteReason = 'EXPIRED' | 'SPOILED' | 'OVERBOUGHT' | 'LEFTOVERS' | 'OTHER';
export type Priority = 'LOW' | 'MEDIUM' | 'HIGH';
export type MealType = 'BREAKFAST' | 'LUNCH' | 'DINNER' | 'SNACK';
export type Source = 'AI' | 'KNOWLEDGE_BASE' | 'MANUAL';

export interface Profile {
  id: string;
  name: string;
  email: string;
  dailyCalorieGoal: number;
  dailyWaterGoalMl: number;
  expiryWarningDays: number;
  household: { id: string; name: string; role: HouseholdRole };
}

export interface AuthResponse {
  token: string;
  user: Profile;
}

export interface PantryItem {
  id: string;
  name: string;
  quantity: number;
  unit: QuantityUnit;
  category: FoodCategory;
  location: StorageLocation;
  expiryDate: string;
  daysUntilExpiry: number;
  status: ExpiryStatus;
  lowStockThreshold: number | null;
  lowStock: boolean;
  notes: string | null;
  addedBy: string | null;
  updatedBy: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface PantryItemInput {
  name: string;
  quantity: number;
  unit: QuantityUnit;
  category: FoodCategory;
  location: StorageLocation;
  expiryDate: string;
  lowStockThreshold?: number | null;
  notes?: string | null;
}

export interface PantrySummary {
  total: number;
  fresh: number;
  expiring: number;
  expired: number;
  lowStock: number;
  byCategory: Partial<Record<FoodCategory, number>>;
  byLocation: Partial<Record<StorageLocation, number>>;
}

export interface Alerts {
  expired: PantryItem[];
  expiring: PantryItem[];
  lowStock: PantryItem[];
}

export interface ItemChangeResult {
  item: PantryItem | null;
  removed: boolean;
}

export interface Classification {
  category: FoodCategory;
  location: StorageLocation;
  shelfLifeDays: number;
  suggestedExpiry: string;
  tip: string;
  source: Source;
}

export interface ShoppingItem {
  id: string;
  name: string;
  quantity: number;
  unit: QuantityUnit;
  category: FoodCategory;
  priority: Priority;
  purchased: boolean;
  purchasedAt: string | null;
  notes: string | null;
  addedBy: string | null;
  createdAt: string;
}

export interface ShoppingItemInput {
  name: string;
  quantity?: number;
  unit?: QuantityUnit;
  category?: FoodCategory | null;
  priority?: Priority;
  notes?: string | null;
}

export interface ShoppingSuggestion {
  pantryItemId: string;
  name: string;
  category: FoodCategory;
  reason: 'EXPIRED' | 'EXPIRING' | 'LOW_STOCK';
}

export interface WasteEntry {
  id: string;
  name: string;
  category: FoodCategory;
  quantity: number;
  unit: QuantityUnit;
  reason: WasteReason;
  estimatedValue: number;
  wastedOn: string;
  loggedBy: string | null;
  createdAt: string;
}

export interface WasteAnalytics {
  days: number;
  totalItems: number;
  totalValue: number;
  previousTotalItems: number;
  previousTotalValue: number;
  massKg: number;
  volumeL: number;
  countUnits: number;
  byCategory: { category: FoodCategory; count: number; value: number }[];
  byReason: { reason: WasteReason; count: number }[];
  daily: { date: string; count: number; value: number }[];
  topItems: { name: string; count: number }[];
}

export interface Totals {
  calories: number;
  protein: number;
  carbs: number;
  fat: number;
  fiber: number;
  sugar: number;
  sodium: number;
}

export interface MealEntry extends Totals {
  id: string;
  mealType: MealType;
  name: string;
  quantity: number;
  unit: QuantityUnit;
  source: Source;
  pantryItemId: string | null;
  createdAt: string;
}

export interface DayView {
  date: string;
  calorieGoal: number;
  waterGoalMl: number;
  waterMl: number;
  notes: string | null;
  totals: Totals;
  meals: { mealType: MealType; calories: number; entries: MealEntry[] }[];
}

export interface NutritionHistory {
  days: number;
  calorieGoal: number;
  daysLogged: number;
  averageCalories: number;
  averageProtein: number;
  averageCarbs: number;
  averageFat: number;
  series: { date: string; calories: number; protein: number; carbs: number; fat: number; waterMl: number }[];
}

export interface AddEntryResult {
  added: MealEntry[];
  messages: string[];
  day: DayView;
}

export interface RecipeIdea {
  title: string;
  description: string;
  minutes: number | null;
  ingredients: string[];
  instructions: string[];
  usesFromPantry: string[];
}

export interface RecipeSuggestions {
  pantryIngredients: string[];
  expiringSoon: string[];
  recipes: RecipeIdea[];
  source: Source;
}

export interface SavedRecipe {
  id: string;
  title: string;
  description: string | null;
  minutes: number | null;
  ingredients: string[];
  instructions: string[];
  favorite: boolean;
  createdAt: string;
}

export interface HouseholdSummary {
  id: string;
  name: string;
  description: string | null;
  role: HouseholdRole;
  memberCount: number;
  active: boolean;
}

export interface HouseholdMember {
  userId: string;
  name: string;
  email: string;
  role: HouseholdRole;
  joinedAt: string;
}

export interface HouseholdDetail {
  id: string;
  name: string;
  description: string | null;
  role: HouseholdRole;
  inviteCode: string | null;
  membersCanDelete: boolean;
  active: boolean;
  createdAt: string;
  members: HouseholdMember[];
}

export interface Dashboard {
  userName: string;
  householdName: string;
  memberCount: number;
  pantry: PantrySummary;
  needsAttention: PantryItem[];
  recentlyAdded: PantryItem[];
  shoppingPending: number;
  wasteItems30d: number;
  wasteValue30d: number;
  wasteItemsPrev30d: number;
  caloriesToday: number;
  calorieGoal: number;
  waterTodayMl: number;
  waterGoalMl: number;
}
