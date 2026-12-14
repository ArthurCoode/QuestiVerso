import dynamic from "next/dynamic";
import { parseRichText } from "@/lib/rich-text";
import styles from "./rich-text.module.css";

const Formula = dynamic(() => import("./formula"));

export function RichText({ text }: { text: string }) {
  return (
    <div className={styles.text}>
      {parseRichText(text).map((block, index) =>
        block.kind === "formula" ? (
          <div key={index} className={styles.display} tabIndex={0} role="group" aria-label="Fórmula">
            <Formula value={block.value} display />
          </div>
        ) : (
          <p key={index}>
            {block.content.map((part, position) =>
              part.kind === "formula" ? (
                <Formula key={position} value={part.value} display={false} />
              ) : (
                <span key={position}>{part.value}</span>
              ),
            )}
          </p>
        ),
      )}
    </div>
  );
}
