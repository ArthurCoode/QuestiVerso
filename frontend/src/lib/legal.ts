export const TERMS_VERSION = "2026-12-20";

export const TERMS_DATE = "20 de dezembro de 2026";

export function legalContact() {
  return {
    controller: process.env.LEGAL_CONTROLLER || null,
    email: process.env.PRIVACY_CONTACT_EMAIL || null,
  };
}
