"use client";

import { useRef, useState, type CSSProperties } from "react";
import styles from "./action-menu.module.css";
import { Icon, type IconName } from "./icons";

export type Action = { label: string; icon: IconName; danger?: boolean; onSelect: () => void };

const MENU_WIDTH = 224;

export function ActionMenu({ label, actions, className }: { label: string; actions: Action[]; className?: string }) {
  const triggerRef = useRef<HTMLButtonElement>(null);
  const dialogRef = useRef<HTMLDialogElement>(null);
  const [anchor, setAnchor] = useState<CSSProperties>();

  function open() {
    const rect = triggerRef.current?.getBoundingClientRect();
    if (rect) {
      setAnchor({
        "--menu-top": `${Math.min(rect.bottom + 6, window.innerHeight - 200)}px`,
        "--menu-left": `${Math.max(8, Math.min(rect.right - MENU_WIDTH, window.innerWidth - MENU_WIDTH - 8))}px`,
      } as CSSProperties);
    }
    dialogRef.current?.showModal();
  }

  function close() {
    dialogRef.current?.close();
  }

  return (
    <>
      <button ref={triggerRef} type="button" className={`${styles.trigger} ${className ?? ""}`} aria-label={label} aria-haspopup="dialog" onClick={open}>
        <Icon name="more" />
      </button>
      <dialog
        ref={dialogRef}
        className={styles.menu}
        style={anchor}
        aria-label={label}
        onClick={(event) => {
          if (event.target === event.currentTarget) {
            close();
          }
        }}
      >
        <div className={styles.list}>
          {actions.map((action) => (
            <button
              key={action.label}
              type="button"
              className={styles.item}
              data-danger={action.danger ? "" : undefined}
              onClick={() => {
                close();
                action.onSelect();
              }}
            >
              <Icon name={action.icon} />
              {action.label}
            </button>
          ))}
          <button type="button" className={`${styles.item} ${styles.cancel}`} onClick={close}>
            <Icon name="close" />
            Cancelar
          </button>
        </div>
      </dialog>
    </>
  );
}
