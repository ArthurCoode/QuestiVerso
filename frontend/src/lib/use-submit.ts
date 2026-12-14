"use client";

import { useEffect, useRef, useState, type FormEvent } from "react";
import { ApiError } from "./api-error";

type State = { pending: boolean; message?: string; fields: Record<string, string> };

export function useSubmit(action: (form: FormData) => Promise<void>) {
  const formRef = useRef<HTMLFormElement>(null);
  const [state, setState] = useState<State>({ pending: false, fields: {} });

  useEffect(() => {
    if (Object.keys(state.fields).length > 0) {
      formRef.current?.querySelector<HTMLElement>("[aria-invalid='true'], [data-invalid='true']")?.focus();
    }
  }, [state.fields]);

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
      setState({
        pending: false,
        message: known ? error.message : "Algo deu errado. Tente de novo.",
        fields: known ? error.fields : {},
      });
      return;
    }
    setState({ pending: false, fields: {} });
  }

  return { formRef, onSubmit, pending: state.pending, message: state.message, fields: state.fields };
}
