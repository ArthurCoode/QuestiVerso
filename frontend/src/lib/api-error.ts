export class ApiError extends Error {
  constructor(
    readonly status: number,
    message: string,
    readonly fields: Record<string, string> = {},
  ) {
    super(message);
    this.name = "ApiError";
  }
}

const GENERIC_MESSAGES: Record<number, string> = {
  400: "Confira os dados informados.",
  404: "Não encontramos o que você pediu.",
};

export async function toApiError(response: Response): Promise<ApiError> {
  const problem = await response.json().catch(() => null);
  const fields: Record<string, string> = problem?.errors ?? {};
  const isOurMessage = Object.keys(fields).length > 0 || [401, 403, 404, 409, 410, 429].includes(response.status);
  const message =
    (isOurMessage && typeof problem?.detail === "string" && problem.detail) ||
    GENERIC_MESSAGES[response.status] ||
    "Algo deu errado do nosso lado. Tente de novo em instantes.";
  const reference = response.status >= 500 && typeof problem?.reference === "string" ? problem.reference : null;
  return new ApiError(response.status, reference ? `${message} Se continuar, informe o código ${reference}.` : message, fields);
}
