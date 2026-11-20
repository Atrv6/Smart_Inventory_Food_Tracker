import { BarChart3, CalendarClock, ChefHat, Flame, ShoppingCart, Sparkles, Users } from 'lucide-react';
import { Link } from 'react-router';
import { Logo } from '../components/Logo';

const FEATURES = [
  { icon: CalendarClock, title: 'Expiry tracking that stays accurate', text: 'Status is recalculated every time you look, with alerts before things go off.' },
  { icon: Sparkles, title: 'Smart fill', text: 'Type “spinach” and get the category, best storage spot and a suggested expiry date.' },
  { icon: ChefHat, title: 'Recipes from what you have', text: 'Ideas built around the ingredients that expire first. Save your favourites.' },
  { icon: ShoppingCart, title: 'Shopping that closes the loop', text: 'Low-stock suggestions, and purchased items move into the pantry in one tap.' },
  { icon: Users, title: 'Shared households', text: 'Invite family or flatmates with a code. Roles control who can remove items.' },
  { icon: BarChart3, title: 'Waste insights', text: 'See what gets thrown away, why, and what it costs — then watch it drop.' },
  { icon: Flame, title: 'Nutrition diary', text: 'Log meals straight from the pantry with calorie and macro estimates.' },
];

const PREVIEW = [
  { emoji: '🥬', name: 'Spinach', meta: 'Fridge · 200 g', label: 'Expires tomorrow', tone: 'text-amber-600 bg-amber-50 dark:bg-amber-500/10' },
  { emoji: '🍗', name: 'Chicken breast', meta: 'Fridge · 600 g', label: 'Expires today', tone: 'text-amber-600 bg-amber-50 dark:bg-amber-500/10' },
  { emoji: '🍓', name: 'Strawberries', meta: 'Fridge · 250 g', label: 'Expired yesterday', tone: 'text-rose-600 bg-rose-50 dark:bg-rose-500/10' },
  { emoji: '🍚', name: 'Basmati rice', meta: 'Pantry · 2 kg', label: '10 months left', tone: 'text-emerald-700 bg-emerald-50 dark:bg-emerald-500/10' },
];

export function LandingPage() {
  return (
    <div className="min-h-screen bg-gradient-to-b from-emerald-50/70 via-stone-50 to-stone-50 dark:from-emerald-950/30 dark:via-stone-950 dark:to-stone-950">
      <header className="mx-auto flex max-w-6xl items-center justify-between px-5 py-5">
        <Logo />
        <nav className="flex items-center gap-2">
          <Link to="/login" className="rounded-xl px-4 py-2 text-sm font-medium text-stone-700 hover:bg-white/70 dark:text-stone-300 dark:hover:bg-stone-800">
            Sign in
          </Link>
          <Link to="/register" className="rounded-xl bg-brand-600 px-4 py-2 text-sm font-medium text-white shadow-sm hover:bg-brand-700">
            Get started
          </Link>
        </nav>
      </header>

      <section className="mx-auto grid max-w-6xl items-center gap-12 px-5 pt-10 pb-20 lg:grid-cols-2 lg:pt-16">
        <div>
          <span className="inline-flex items-center gap-1.5 rounded-full bg-white px-3 py-1 text-xs font-medium text-brand-700 shadow-sm ring-1 ring-brand-600/10 dark:bg-stone-900 dark:text-brand-300">
            <Sparkles className="h-3.5 w-3.5" /> Works offline-first, AI optional
          </span>
          <h1 className="mt-5 text-4xl font-semibold tracking-tight text-balance sm:text-5xl lg:text-6xl">
            Know what's in your kitchen. <span className="text-brand-600">Waste less of it.</span>
          </h1>
          <p className="mt-5 max-w-xl text-lg text-pretty text-stone-600 dark:text-stone-400">
            SmartPantry tracks everything in your fridge and cupboards, warns you before food expires, and turns
            what's about to go off into dinner.
          </p>
          <div className="mt-8 flex flex-wrap gap-3">
            <Link to="/register" className="rounded-xl bg-brand-600 px-6 py-3 text-base font-medium text-white shadow-lg shadow-brand-600/20 hover:bg-brand-700">
              Create a free account
            </Link>
            <Link to="/login" className="rounded-xl bg-white px-6 py-3 text-base font-medium text-stone-800 shadow-sm ring-1 ring-stone-200 hover:bg-stone-50 dark:bg-stone-900 dark:text-stone-100 dark:ring-stone-800">
              I have an account
            </Link>
          </div>
        </div>

        <div className="relative">
          <div className="absolute -inset-6 -z-10 rounded-[2rem] bg-gradient-to-tr from-brand-200/50 to-amber-100/60 blur-2xl dark:from-brand-900/30 dark:to-amber-900/10" />
          <div className="card p-5">
            <div className="mb-4 flex items-center justify-between">
              <p className="font-semibold">Needs attention</p>
              <span className="rounded-full bg-rose-50 px-2 py-0.5 text-xs font-medium text-rose-700 dark:bg-rose-500/10 dark:text-rose-300">3 items</span>
            </div>
            <ul className="space-y-2">
              {PREVIEW.map((p) => (
                <li key={p.name} className="flex items-center gap-3 rounded-xl border border-stone-100 p-3 dark:border-stone-800">
                  <span className="grid h-10 w-10 place-items-center rounded-xl bg-stone-50 text-xl dark:bg-stone-800">{p.emoji}</span>
                  <span className="flex-1">
                    <span className="block text-sm font-medium">{p.name}</span>
                    <span className="text-xs text-stone-500">{p.meta}</span>
                  </span>
                  <span className={`rounded-full px-2 py-0.5 text-xs font-medium ${p.tone}`}>{p.label}</span>
                </li>
              ))}
            </ul>
            <div className="mt-4 rounded-xl bg-brand-50 p-3 text-sm dark:bg-brand-500/10">
              <span className="font-medium text-brand-800 dark:text-brand-300">Tonight: </span>
              <span className="text-brand-900/80 dark:text-brand-200/80">Chicken & spinach stir-fry — uses 2 expiring items.</span>
            </div>
          </div>
        </div>
      </section>

      <section className="mx-auto max-w-6xl px-5 pb-24">
        <h2 className="text-center text-2xl font-semibold tracking-tight sm:text-3xl">Everything your kitchen needs</h2>
        <div className="mt-10 grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          {FEATURES.map(({ icon: Icon, title, text }) => (
            <div key={title} className="card p-5">
              <div className="mb-3 grid h-10 w-10 place-items-center rounded-xl bg-brand-50 text-brand-600 dark:bg-brand-500/10 dark:text-brand-400">
                <Icon className="h-5 w-5" />
              </div>
              <h3 className="font-semibold">{title}</h3>
              <p className="mt-1 text-sm text-stone-600 dark:text-stone-400">{text}</p>
            </div>
          ))}
        </div>
      </section>

      <footer className="border-t border-stone-200 py-8 text-center text-sm text-stone-500 dark:border-stone-800">
        SmartPantry · Spring Boot + React + PostgreSQL
      </footer>
    </div>
  );
}
