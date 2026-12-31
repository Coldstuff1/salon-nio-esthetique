/** One piece of a policy section: a paragraph, a bullet list, or a list of terms with their explanation. */
export type PolicyBlock = string | { list: string[] } | { terms: { term: string; text: string }[] }

export interface PolicySection {
  /** anchor in the page's address; the same in both languages, so switching language keeps links working */
  id: string
  title: string
  blocks: PolicyBlock[]
}

/**
 * The privacy policy in one language. It describes what the code and the production setup really do: change it
 * (both languages, and `updated`) along with what is collected, who it goes to or how long it is kept.
 */
export interface PrivacyPolicy {
  intro: string[]
  contents: string
  sections: PolicySection[]
  contact: { title: string; role: string; email: string }
}

/** When the policy last changed, `YYYY-MM-DD`. */
export const updated = '2026-12-31'

/** The person responsible for the protection of personal information (Law 25); `role` is per language. */
export const privacyOfficer = { name: 'Samuel Faubert', email: 'samuel.faubert@mail.mcgill.ca' }
