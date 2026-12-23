"use client";

import { useEffect, useRef, useState, type ChangeEvent } from "react";
import { apiSend } from "@/lib/api-client";
import { ApiError } from "@/lib/api-error";
import { uploadImage } from "@/lib/image-upload";
import type { Profile } from "@/lib/types";
import { useSubmit } from "@/lib/use-submit";
import sheet from "./answers-sheet.module.css";
import { Avatar } from "./avatar";
import { Field } from "./field";
import styles from "./profile-editor.module.css";

export type Draft = { displayName: string; bio: string; avatar: string | null };

type Photo = { id: string | null; url: string | null };

type Props = { open: boolean; profile: Profile; onDraft: (draft: Draft) => void; onClose: (saved: boolean) => void };

const MAX_BIO = 300;

export function ProfileEditor({ open, profile, onDraft, onClose }: Props) {
  const dialogRef = useRef<HTMLDialogElement>(null);

  useEffect(() => {
    const dialog = dialogRef.current;
    if (open && dialog && !dialog.open) {
      dialog.showModal();
    } else if (!open && dialog?.open) {
      dialog.close();
    }
  }, [open]);

  return (
    <dialog
      ref={dialogRef}
      className={`${sheet.sheet} ${styles.editor}`}
      aria-labelledby="editar-perfil-titulo"
      onCancel={(event) => {
        event.preventDefault();
        onClose(false);
      }}
    >
      {open && <EditorForm profile={profile} onDraft={onDraft} onClose={onClose} />}
    </dialog>
  );
}

function EditorForm({ profile, onDraft, onClose }: Omit<Props, "open">) {
  const [displayName, setDisplayName] = useState(profile.displayName);
  const [bio, setBio] = useState(profile.bio ?? "");
  const [photo, setPhoto] = useState<Photo>({ id: null, url: profile.avatar ?? null });
  const [uploading, setUploading] = useState(false);
  const [photoError, setPhotoError] = useState<string>();

  function change(next: Partial<Draft>) {
    const draft = { displayName, bio, avatar: photo.url, ...next };
    onDraft({ ...draft, displayName: draft.displayName.trim() || profile.displayName });
  }

  const { formRef, onSubmit, onChange, pending, message, fields } = useSubmit(async () => {
    if (photo.url !== (profile.avatar ?? null)) {
      if (photo.id) {
        await apiSend("PUT", "/api/me/avatar", { imageId: photo.id });
      } else {
        await apiSend("DELETE", "/api/me/avatar");
      }
    }
    await apiSend("PUT", "/api/me/profile", { displayName, bio });
    onClose(true);
  });

  async function pick(event: ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0];
    event.target.value = "";
    if (!file) {
      return;
    }
    setUploading(true);
    setPhotoError(undefined);
    try {
      const uploaded = await uploadImage(file, "avatar");
      setPhoto({ id: uploaded.id, url: uploaded.url });
      change({ avatar: uploaded.url });
    } catch (error) {
      setPhotoError(error instanceof ApiError ? error.message : "Não foi possível enviar a foto.");
    } finally {
      setUploading(false);
    }
  }

  function removePhoto() {
    setPhoto({ id: null, url: null });
    change({ avatar: null });
  }

  return (
    <form ref={formRef} className={styles.form} onSubmit={onSubmit} onChange={onChange} noValidate>
      <header className={styles.head}>
        <button type="button" className={styles.cancel} onClick={() => onClose(false)} disabled={pending}>
          Cancelar
        </button>
        <h2 id="editar-perfil-titulo">Editar perfil</h2>
        <button type="submit" className={styles.save} disabled={pending || uploading}>
          {pending ? "Salvando..." : "Salvar"}
        </button>
      </header>

      <div className={styles.body}>
        <div className={styles.photo}>
          <Avatar name={displayName || profile.displayName} src={photo.url} size="large" />
          <div className={styles.photoActions}>
            <label className={styles.link}>
              <input type="file" accept="image/*" className="visually-hidden" onChange={pick} disabled={uploading} />
              {uploading ? "Enviando foto..." : photo.url ? "Trocar foto" : "Adicionar foto"}
            </label>
            {photo.url && !uploading && (
              <button type="button" className={styles.remove} onClick={removePhoto}>
                Remover foto
              </button>
            )}
          </div>
          {photoError && (
            <p role="alert" className={styles.error}>
              {photoError}
            </p>
          )}
        </div>

        <Field label="Nome de exibição" error={fields.displayName}>
          {(control) => (
            <input
              {...control}
              data-field="displayName"
              value={displayName}
              maxLength={60}
              autoComplete="name"
              onChange={(event) => {
                setDisplayName(event.target.value);
                change({ displayName: event.target.value });
              }}
            />
          )}
        </Field>

        <div className={styles.readonly}>
          <span>Nome de usuário</span>
          <p>@{profile.username}</p>
        </div>

        <Field label="Bio" hint={`${bio.length}/${MAX_BIO} · conte o que te deixa curioso.`} error={fields.bio}>
          {(control) => (
            <textarea
              {...control}
              data-field="bio"
              rows={3}
              maxLength={MAX_BIO}
              value={bio}
              onChange={(event) => {
                setBio(event.target.value);
                change({ bio: event.target.value });
              }}
            />
          )}
        </Field>

        {message && (
          <p role="alert" className={styles.error}>
            {fields.imageId ?? message}
          </p>
        )}
        <p className={styles.note}>Atrás desta tela está o seu perfil: ele muda enquanto você digita.</p>
      </div>
    </form>
  );
}
