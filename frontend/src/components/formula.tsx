import katex from "katex";

export default function Formula({ value, display }: { value: string; display: boolean }) {
  const html = katex.renderToString(value, {
    displayMode: display,
    throwOnError: false,
    errorColor: "#f2917f",
    strict: false,
    trust: false,
    maxSize: 10,
    maxExpand: 100,
  });
  return <span dangerouslySetInnerHTML={{ __html: html }} />;
}
