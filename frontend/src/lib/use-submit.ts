"use client";

import { useEffect, useRef, useState, type FormEvent } from "react";
import { ApiError } from "./api-error";

type State = { pending: boolean; message?: string; fields: Record<string, string> };

export function useSubmit(action: (form: FormData) => Promise<void>) {
  const formRef = useRef<HTMLFormElement>(null);
  const [state, setState] = useState<State>({ pending: false, fields: {} });
  const [focusRequest, setFocusRequest] = useState(0);

  useEffect(() => {
    if (focusRequest > 0) {
      formRef.current?.querySelector<HTMLElement>("[aria-invalid='true'], [data-invalid='true']")?.focus();
    }
  }, [focusRequest]);

  async function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (state.pending) {
      return;
    }
    const form = new FormData(event.currentTarget);
    setState({ pending: true, fields: {} });
    try {
      await action(form);
    } catch (error) {
      const known = error instanceof ApiError;
      const repeatsAField = known && Object.values(error.fields).includes(error.message);
      setState({
        pending: false,
        message: repeatsAField ? undefined : known ? error.message : "Algo deu errado. Tente de novo.",
        fields: known ? error.fields : {},
      });
      if (known && Object.keys(error.fields).length > 0) {
        setFocusRequest((count) => count + 1);
      }
      return;
    }
    setState({ pending: false, fields: {} });
  }

  function onChange(event: FormEvent<HTMLFormElement>) {
    const target = event.target as HTMLElement;
    const key = target.dataset.field ?? target.getAttribute("name");
    setState((current) => {
      if (!current.message && Object.keys(current.fields).length === 0) {
        return current;
      }
      const fields = key ? Object.fromEntries(Object.entries(current.fields).filter(([name]) => name !== key && !name.startsWith(`${key}[`))) : current.fields;
      return { ...current, message: undefined, fields };
    });
  }

  return { formRef, onSubmit, onChange, pending: state.pending, message: state.message, fields: state.fields };
}
