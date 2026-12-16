import { apiUpload } from "./api-client";
import { ApiError } from "./api-error";

export type ImagePurpose = "quest" | "avatar";

export type UploadedImage = { id: string; url: string; width: number; height: number };

export const MAX_UPLOAD_BYTES = 5 * 1024 * 1024;

const LONGEST_SIDE: Record<ImagePurpose, number> = { quest: 1600, avatar: 768 };

const QUALITY = 0.88;

export function fitWithin(width: number, height: number, longest: number): { width: number; height: number } {
  const scale = Math.min(1, longest / Math.max(width, height));
  return { width: Math.max(1, Math.round(width * scale)), height: Math.max(1, Math.round(height * scale)) };
}

export function isImageFile(file: File): boolean {
  return file.type.startsWith("image/");
}

async function shrink(file: File, purpose: ImagePurpose): Promise<Blob> {
  const bitmap = await createImageBitmap(file);
  try {
    const size = fitWithin(bitmap.width, bitmap.height, LONGEST_SIDE[purpose]);
    const canvas = document.createElement("canvas");
    canvas.width = size.width;
    canvas.height = size.height;
    const context = canvas.getContext("2d");
    if (!context) {
      throw new Error("canvas");
    }
    context.fillStyle = "#0e0f14";
    context.fillRect(0, 0, size.width, size.height);
    context.drawImage(bitmap, 0, 0, size.width, size.height);
    return await new Promise<Blob>((resolve, reject) =>
      canvas.toBlob((blob) => (blob ? resolve(blob) : reject(new Error("blob"))), "image/jpeg", QUALITY),
    );
  } finally {
    bitmap.close();
  }
}

export async function uploadImage(file: File, purpose: ImagePurpose): Promise<UploadedImage> {
  if (!isImageFile(file)) {
    throw new ApiError(400, "Escolha um arquivo de imagem.");
  }
  let blob: Blob;
  try {
    blob = await shrink(file, purpose);
  } catch {
    throw new ApiError(400, "Não conseguimos abrir esta imagem. Tente outra.");
  }
  if (blob.size > MAX_UPLOAD_BYTES) {
    throw new ApiError(413, "Use uma imagem de até 5 MB.");
  }
  const form = new FormData();
  form.append("file", blob, "imagem.jpg");
  try {
    return await apiUpload<UploadedImage>(`/api/media?purpose=${purpose}`, form);
  } catch (error) {
    if (error instanceof ApiError && error.fields.file) {
      throw new ApiError(error.status, error.fields.file);
    }
    throw error;
  }
}
