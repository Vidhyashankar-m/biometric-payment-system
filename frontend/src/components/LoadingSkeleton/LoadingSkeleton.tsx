export function SkeletonBox({ className = '' }: { className?: string }) {
  return (
    <div
      className={`animate-pulse rounded-xl bg-slate-200/70 ${className}`}
      aria-hidden="true"
    />
  );
}

export function DashboardSkeleton() {
  return (
    <div className="space-y-6">
      <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        {[1, 2, 3, 4].map((i) => (
          <div key={i} className="card-surface p-5">
            <SkeletonBox className="h-4 w-28" />
            <SkeletonBox className="mt-3 h-8 w-36" />
            <SkeletonBox className="mt-3 h-3 w-24" />
          </div>
        ))}
      </div>
      <div className="grid gap-6 lg:grid-cols-3">
        <div className="card-surface p-6 lg:col-span-2">
          <SkeletonBox className="h-5 w-44" />
          <SkeletonBox className="mt-6 h-64 w-full" />
        </div>
        <div className="card-surface p-6">
          <SkeletonBox className="h-5 w-36" />
          <div className="mt-5 space-y-3">
            {[1, 2, 3, 4].map((i) => (
              <SkeletonBox key={i} className="h-14 w-full" />
            ))}
          </div>
        </div>
      </div>
    </div>
  );
}
