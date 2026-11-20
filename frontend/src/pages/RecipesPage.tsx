import { clsx } from 'clsx';
import { Bookmark, BookmarkCheck, ChefHat, ChevronDown, Clock, Package, RefreshCw, Sparkles, Star, Trash2 } from 'lucide-react';
import { useState } from 'react';
import { Link } from 'react-router';
import { toast } from 'sonner';
import { Badge, Button, Card, EmptyState, ErrorState, PageHeader, Segmented, Skeleton } from '../components/ui';
import { useRecipeMutations, useRecipeSuggestions, useSavedRecipes } from '../lib/queries';
import type { RecipeIdea, SavedRecipe } from '../lib/types';

function RecipeBody({ ingredients, instructions }: { ingredients: string[]; instructions: string[] }) {
  return (
    <div className="grid gap-6 border-t border-stone-100 px-5 py-4 sm:grid-cols-5 dark:border-stone-800">
      <div className="sm:col-span-2">
        <h4 className="mb-2 text-sm font-semibold">Ingredients</h4>
        <ul className="space-y-1.5 text-sm text-stone-600 dark:text-stone-300">
          {ingredients.map((i, idx) => (
            <li key={idx} className="flex gap-2">
              <span className="mt-2 h-1.5 w-1.5 shrink-0 rounded-full bg-brand-500" />
              {i}
            </li>
          ))}
        </ul>
      </div>
      <div className="sm:col-span-3">
        <h4 className="mb-2 text-sm font-semibold">Method</h4>
        <ol className="space-y-3 text-sm text-stone-600 dark:text-stone-300">
          {instructions.map((s, idx) => (
            <li key={idx} className="flex gap-3">
              <span className="grid h-6 w-6 shrink-0 place-items-center rounded-full bg-stone-100 text-xs font-semibold text-stone-700 dark:bg-stone-800 dark:text-stone-300">
                {idx + 1}
              </span>
              <span className="pt-0.5">{s}</span>
            </li>
          ))}
        </ol>
      </div>
    </div>
  );
}

function IdeaCard({ recipe, expiring, saved }: { recipe: RecipeIdea; expiring: Set<string>; saved: boolean }) {
  const [open, setOpen] = useState(false);
  const { save } = useRecipeMutations();
  return (
    <Card className="overflow-hidden">
      <div className="p-5">
        <div className="flex items-start justify-between gap-3">
          <div>
            <h3 className="text-lg font-semibold">{recipe.title}</h3>
            {recipe.description && <p className="mt-1 text-sm text-stone-500 dark:text-stone-400">{recipe.description}</p>}
          </div>
          <Button
            variant={saved ? 'subtle' : 'secondary'}
            size="sm"
            disabled={saved}
            loading={save.isPending}
            onClick={() =>
              save.mutate(recipe, {
                onSuccess: () => toast.success('Saved to your recipes'),
                onError: (e) => toast.error(e.message),
              })
            }
          >
            {saved ? <BookmarkCheck className="h-4 w-4" /> : <Bookmark className="h-4 w-4" />}
            {saved ? 'Saved' : 'Save'}
          </Button>
        </div>
        <div className="mt-3 flex flex-wrap items-center gap-1.5">
          {recipe.minutes && (
            <Badge>
              <Clock className="h-3 w-3" /> {recipe.minutes} min
            </Badge>
          )}
          {recipe.usesFromPantry.map((u) => (
            <Badge key={u} tone={expiring.has(u.toLowerCase()) ? 'amber' : 'green'}>
              {expiring.has(u.toLowerCase()) ? '⏳' : '✓'} {u}
            </Badge>
          ))}
        </div>
        <button onClick={() => setOpen((o) => !o)} className="mt-4 inline-flex cursor-pointer items-center gap-1 text-sm font-medium text-brand-700 hover:underline dark:text-brand-400">
          {open ? 'Hide recipe' : 'Show recipe'} <ChevronDown className={clsx('h-4 w-4 transition', open && 'rotate-180')} />
        </button>
      </div>
      {open && <RecipeBody ingredients={recipe.ingredients} instructions={recipe.instructions} />}
    </Card>
  );
}

function SavedCard({ recipe }: { recipe: SavedRecipe }) {
  const [open, setOpen] = useState(false);
  const { favorite, remove } = useRecipeMutations();
  return (
    <Card className="overflow-hidden">
      <div className="flex items-start gap-3 p-5">
        <button
          onClick={() => favorite.mutate({ id: recipe.id, favorite: !recipe.favorite })}
          className="mt-0.5 cursor-pointer text-stone-300 transition hover:text-amber-400"
          aria-label={recipe.favorite ? 'Remove from favourites' : 'Add to favourites'}
        >
          <Star className={clsx('h-5 w-5', recipe.favorite && 'fill-amber-400 text-amber-400')} />
        </button>
        <div className="min-w-0 flex-1">
          <h3 className="font-semibold">{recipe.title}</h3>
          {recipe.description && <p className="mt-0.5 text-sm text-stone-500 dark:text-stone-400">{recipe.description}</p>}
          <div className="mt-2 flex items-center gap-3 text-xs text-stone-500">
            {recipe.minutes && (
              <span className="inline-flex items-center gap-1">
                <Clock className="h-3 w-3" /> {recipe.minutes} min
              </span>
            )}
            <span>{recipe.ingredients.length} ingredients</span>
            <button onClick={() => setOpen((o) => !o)} className="cursor-pointer font-medium text-brand-700 hover:underline dark:text-brand-400">
              {open ? 'Hide' : 'View'}
            </button>
          </div>
        </div>
        <Button variant="ghost" size="icon" onClick={() => remove.mutate(recipe.id, { onSuccess: () => toast.success('Recipe removed') })} aria-label="Delete recipe">
          <Trash2 className="h-4 w-4" />
        </Button>
      </div>
      {open && <RecipeBody ingredients={recipe.ingredients} instructions={recipe.instructions} />}
    </Card>
  );
}

export default function RecipesPage() {
  const [tab, setTab] = useState<'ideas' | 'saved'>('ideas');
  const ideas = useRecipeSuggestions();
  const saved = useSavedRecipes();
  const { refresh } = useRecipeMutations();
  const savedTitles = new Set((saved.data ?? []).map((r) => r.title.toLowerCase()));
  const expiring = new Set((ideas.data?.expiringSoon ?? []).map((s) => s.toLowerCase()));

  return (
    <div>
      <PageHeader
        title="Recipes"
        description="Ideas built around what's in your pantry, with soon-to-expire ingredients first."
        actions={
          <>
            <Segmented
              value={tab}
              onChange={setTab}
              options={[
                { value: 'ideas', label: 'Ideas' },
                { value: 'saved', label: `Saved${saved.data?.length ? ` · ${saved.data.length}` : ''}` },
              ]}
            />
            {tab === 'ideas' && (
              <Button variant="secondary" onClick={() => refresh.mutate()} loading={refresh.isPending} disabled={!ideas.data?.pantryIngredients.length}>
                <RefreshCw className="h-4 w-4" /> New ideas
              </Button>
            )}
          </>
        }
      />

      {tab === 'ideas' ? (
        ideas.isError ? (
          <ErrorState error={ideas.error} onRetry={() => ideas.refetch()} />
        ) : ideas.isPending || refresh.isPending ? (
          <div className="space-y-4">
            {[0, 1, 2].map((i) => (
              <Skeleton key={i} className="h-36" />
            ))}
          </div>
        ) : !ideas.data || ideas.data.recipes.length === 0 ? (
          <Card>
            <EmptyState
              icon={<Package className="h-6 w-6" />}
              title="Nothing to cook with yet"
              description="Add some food to your pantry and we'll suggest recipes that use it up."
              action={
                <Link to="/pantry" className="inline-flex h-10 items-center rounded-xl bg-brand-600 px-4 text-sm font-medium text-white hover:bg-brand-700">
                  Go to pantry
                </Link>
              }
            />
          </Card>
        ) : (
          <div className="space-y-4">
            <div className="flex flex-wrap items-center gap-2 text-sm text-stone-600 dark:text-stone-400">
              <Sparkles className="h-4 w-4 text-brand-600" />
              <span>
                Based on {ideas.data.pantryIngredients.length} pantry items
                {ideas.data.expiringSoon.length > 0 && ', using these first:'}
              </span>
              {ideas.data.expiringSoon.map((e) => (
                <Badge key={e} tone="amber">
                  {e}
                </Badge>
              ))}
              <span className="ml-auto text-xs text-stone-400">{ideas.data.source === 'AI' ? 'AI generated' : 'Built-in recipe templates'}</span>
            </div>
            {ideas.data.recipes.map((r) => (
              <IdeaCard key={r.title} recipe={r} expiring={expiring} saved={savedTitles.has(r.title.toLowerCase())} />
            ))}
          </div>
        )
      ) : saved.isPending ? (
        <Skeleton className="h-40" />
      ) : !saved.data?.length ? (
        <Card>
          <EmptyState icon={<ChefHat className="h-6 w-6" />} title="No saved recipes" description="Save ideas you like and they'll stay here, even after the ingredients are gone." />
        </Card>
      ) : (
        <div className="grid gap-4 lg:grid-cols-2">
          {saved.data.map((r) => (
            <SavedCard key={r.id} recipe={r} />
          ))}
        </div>
      )}
    </div>
  );
}
