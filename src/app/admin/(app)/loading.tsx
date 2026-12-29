export default function AdminLoading() {
  return (
    <div className="flex flex-col gap-6 animate-pulse">
      <div className="flex items-center justify-between">
        <div className="space-y-2">
          <div className="h-3 w-28 rounded bg-[#EDE4D3]" />
          <div className="h-8 w-56 rounded-lg bg-[#EDE4D3]" />
        </div>
        <div className="h-10 w-32 rounded-xl bg-[#EDE4D3]" />
      </div>
      <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        {Array.from({ length: 4 }).map((_, i) => (
          <div key={i} className="h-28 rounded-2xl border border-[#EDE4D3] bg-white p-4">
            <div className="h-3 w-24 rounded bg-[#F1EBDD]" />
            <div className="mt-4 h-7 w-20 rounded bg-[#EDE4D3]" />
          </div>
        ))}
      </div>
      <div className="h-72 rounded-2xl border border-[#EDE4D3] bg-white p-6">
        <div className="h-5 w-44 rounded bg-[#EDE4D3]" />
        <div className="mt-6 space-y-3">
          {Array.from({ length: 5 }).map((_, i) => (
            <div key={i} className="h-10 w-full rounded-lg bg-[#FAF6EE]" />
          ))}
        </div>
      </div>
    </div>
  );
}
