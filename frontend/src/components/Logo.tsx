export function Logo({ light }: { light?: boolean }) {
  return (
    <span className="inline-flex items-center gap-2.5">
      <svg viewBox="0 0 32 32" className="h-8 w-8" aria-hidden>
        <rect width="32" height="32" rx="9" className="fill-brand-600" />
        <path
          d="M16 7c-1.5 2.5-1.6 4.4-.6 6.2C13 12 9 13.2 8.6 17.4 8.2 22 11.6 26 16 26s7.8-4 7.4-8.6C23 13.2 19 12 16.6 13.2c1-1.8.9-3.7-.6-6.2Z"
          fill="#fff"
        />
        <path d="M16.4 9.5c1.6-1.4 3.6-1.8 5.4-1.2-.6 1.8-2.4 3-4.6 3" fill="#a7f3d0" />
      </svg>
      <span className={light ? 'text-lg font-semibold tracking-tight text-white' : 'text-lg font-semibold tracking-tight'}>
        Smart<span className={light ? 'text-emerald-200' : 'text-brand-600'}>Pantry</span>
      </span>
    </span>
  );
}
