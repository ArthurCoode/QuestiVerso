import Image from "next/image";
import { initialOf, toneOf } from "@/lib/feed";
import styles from "./avatar.module.css";

type Props = { name: string; src?: string | null; size?: "small" | "normal" | "large" };

const PIXELS = { small: 32, normal: 40, large: 96 };

export function Avatar({ name, src, size = "normal" }: Props) {
  return (
    <span className={styles.avatar} data-tone={toneOf(name)} data-size={size} aria-hidden="true">
      {src ? <Image src={src} alt="" width={PIXELS[size]} height={PIXELS[size]} unoptimized className={styles.photo} /> : initialOf(name)}
    </span>
  );
}
