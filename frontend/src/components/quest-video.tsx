"use client";

import { useRef, useState } from "react";
import type { Video } from "@/lib/types";
import { clockOf } from "@/lib/video-upload";
import { Icon } from "./icons";
import styles from "./quest-video.module.css";

type Props = { video: Video; title: string };

function ratioOf(video: Video): string {
  if (!video.width || !video.height) {
    return "16 / 9";
  }
  const ratio = Math.min(16 / 9, Math.max(4 / 5, video.width / video.height));
  return String(ratio);
}

export function MediaReviewNote({ text }: { text: string }) {
  return <p className={styles.reviewing}>{text}</p>;
}

export function QuestVideo({ video, title }: Props) {
  const [playing, setPlaying] = useState(false);
  const player = useRef<HTMLVideoElement>(null);

  if (video.reviewing) {
    return <MediaReviewNote text="Vídeo em análise pela moderação" />;
  }

  if (!video.src) {
    return null;
  }

  const duration = video.durationMs ? clockOf(video.durationMs) : null;

  return (
    <div className={styles.frame} style={{ aspectRatio: ratioOf(video) }} data-video={video.id}>
      {playing ? (
        <video
          ref={player}
          className={styles.player}
          src={video.src}
          poster={video.poster ?? undefined}
          controls
          autoPlay
          muted
          playsInline
          preload="metadata"
          aria-label={`Vídeo: ${title}`}
        >
          {video.captions && <track kind="captions" src={video.captions} srcLang="pt-BR" label="Português" default />}
        </video>
      ) : (
        <button type="button" className={styles.cover} onClick={() => setPlaying(true)} aria-label={`Assistir ao vídeo${duration ? ` (${duration})` : ""}: ${title}`}>
          {video.poster && (
            // eslint-disable-next-line @next/next/no-img-element
            <img src={video.poster} alt="" className={styles.poster} loading="lazy" decoding="async" />
          )}
          <span className={styles.play} aria-hidden="true">
            <Icon name="play" />
          </span>
          <span className={styles.badges} aria-hidden="true">
            {duration && <span>{duration}</span>}
            {video.captions && (
              <span>
                <Icon name="captions" /> Legendas
              </span>
            )}
          </span>
        </button>
      )}
    </div>
  );
}
