export type RegistrationRules = { minimumAge: number; minorsEnabled: boolean; ageVerification: boolean; registrationOpen: boolean };

export const ADULT_AGE = 18;

export function ageOn(birthDate: string, today: Date): number | null {
  const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(birthDate);
  if (!match) {
    return null;
  }
  const [year, month, day] = [Number(match[1]), Number(match[2]), Number(match[3])];
  const age = today.getFullYear() - year;
  const before = today.getMonth() + 1 < month || (today.getMonth() + 1 === month && today.getDate() < day);
  return before ? age - 1 : age;
}

export function needsGuardian(birthDate: string, rules: RegistrationRules, today = new Date()): boolean {
  const age = ageOn(birthDate, today);
  return rules.minorsEnabled && age !== null && age >= rules.minimumAge && age < ADULT_AGE;
}
