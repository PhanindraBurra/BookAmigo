"use client";

import { useState, type ReactNode } from "react";
import { CouponForm, type CouponFormValues } from "./CouponForm";

// A coupon's table row, with an Edit button that opens the form below it.
export function CouponRow({ cells, values }: { cells: ReactNode; values: CouponFormValues }) {
  const [editing, setEditing] = useState(false);
  return (
    <>
      <tr className="border-t border-slate-100 align-top">
        {cells}
        <td className="px-4 py-2.5">
          <button onClick={() => setEditing((e) => !e)} className="text-xs font-medium text-teal-600 hover:underline">
            {editing ? "Close" : "Edit"}
          </button>
        </td>
      </tr>
      {editing && (
        <tr className="bg-slate-50">
          <td colSpan={8} className="px-4 py-3">
            <CouponForm initial={values} onDone={() => setEditing(false)} />
          </td>
        </tr>
      )}
    </>
  );
}
