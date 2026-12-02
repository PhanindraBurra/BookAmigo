export function Wordmark({ suffix }: { suffix?: string }) {
  return (
    <>
      <span className="text-teal-600">Book</span>
      <span className="text-gold-500">amigo</span>
      {suffix ? ` ${suffix}` : ""}
    </>
  );
}
