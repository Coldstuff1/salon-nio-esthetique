import type { PrivacyPolicy } from './types'

export default {
  intro: [
    'This policy explains what personal information Salon Nio Esthétique collects through this site, why, who can see it, how long it is kept, and the choices you have. It is written to meet Québec’s Act respecting the protection of personal information in the private sector, as amended by Law 25.',
    'In short: we use your information to manage your appointments. We don’t sell it, we show no advertising, and we use no audience-measurement or ad-tracking tools.',
  ],
  contents: 'On this page',
  sections: [
    {
      id: 'collection',
      title: 'What we collect',
      blocks: [
        'You can browse treatments, products and the team without an account. We collect the following when you use the rest of the site:',
        {
          terms: [
            {
              term: 'Your account',
              text: 'Your username, name, email address and password. The password is stored only in hashed form: nobody at the salon can read it.',
            },
            {
              term: 'Your profile',
              text: 'The name shown on your appointments and, if you give it, your phone number.',
            },
            {
              term: 'Your appointments',
              text: 'The aesthetician, treatments, products, prices, date and time, and whether the appointment was completed, cancelled or missed.',
            },
            {
              term: 'Your notes (optional)',
              text: 'Anything you choose to tell us when booking, such as allergies, sensitivities or preferences. This can include health information; see “Health information” below.',
            },
            {
              term: 'Cancellation reasons (optional)',
              text: 'The reason you give when you cancel an appointment, or the one the salon gives when it cancels yours.',
            },
            {
              term: 'Your notifications',
              text: 'The notifications sent to you, your language and your notification settings. If you turn on push notifications, also the address and keys your browser creates to receive them, and the browser’s type.',
            },
            {
              term: 'Problem reports',
              text: 'If you report a problem: your name, username, email, account type and message, the page you were on, your browser, language and screen size, the site’s version, and a screenshot if you attach one.',
            },
            {
              term: 'Technical logs',
              text: 'IP address, browser, pages requested, sign-ins and sign-in attempts, and changes made while signed in. We use them to keep the site working and secure.',
            },
          ],
        },
        'Most of this comes directly from you or from your use of the site. If you book by phone or in person, an employee may enter your name, phone number, email and notes for you. If you later create an account with the same email address, those appointments are attached to it once the address is verified.',
        'You pay at the salon. The site never asks for or stores payment card information.',
        'For members of the team, the site also holds their working hours, time off, treatments and prices, and the profile they choose to publish (name, photo, biography and work location).',
      ],
    },
    {
      id: 'use',
      title: 'Why we use it',
      blocks: [
        {
          list: [
            'Create your account, verify your email address and sign you in.',
            'Book, change, carry out and cancel your appointments, and set aside the products you choose.',
            'Adapt treatments to the needs you tell us about.',
            'Reach you about an appointment, and send you confirmations, cancellations and reminders.',
            'Answer your questions, requests and problem reports.',
            'Protect the site against robots, fraud and intrusions, and fix faults.',
            'Meet our legal obligations, such as accounting and tax records.',
          ],
        },
        'We send no promotional emails through the site. We make no decisions about you based solely on automated processing, and we don’t use your information to profile or locate you.',
      ],
    },
    {
      id: 'health',
      title: 'Health information',
      blocks: [
        'The notes field is always optional. If you mention an allergy, a skin condition or other health information there, you agree to us using it for one purpose: preparing and performing your treatments safely. Share only what is useful for that.',
        'Notes don’t appear in our emails or push notifications. You can also leave the field empty and talk to your aesthetician in person. To have a note corrected or erased, write to us.',
        'The same goes for the reason you can give when cancelling: it is optional, it doesn’t appear in our emails or notifications, and you don’t need to mention your health. We use it only to understand the cancellation and manage our schedule.',
      ],
    },
    {
      id: 'consent',
      title: 'Your consent',
      blocks: [
        'By giving us your information after being informed of this policy, you agree to its use for the purposes described here. A name and an email address are needed to book online; your phone number, notes and cancellation reasons are optional.',
        'You can withdraw your consent at any time by writing to us. We may then be unable to keep your account or your upcoming appointments, and we may have to keep some information where the law requires it.',
        'For a child under 14, a parent or guardian must give consent and provide the information.',
      ],
    },
    {
      id: 'sharing',
      title: 'Who can see it',
      blocks: [
        'Within the salon:',
        {
          list: [
            'Your aesthetician sees your name, contact details, appointments with them, notes and cancellation reasons.',
            'All the salon’s aestheticians can search for clients by name, email or phone number, in order to book appointments for them.',
            'Administrators can see all appointments, including cancellation reasons, and problem reports, and manage accounts and the site’s systems.',
          ],
        },
        'Outside the salon, we use these service providers, only for what the site needs:',
        {
          terms: [
            {
              term: 'Hosting provider (Canada)',
              text: 'Runs the server holding the site, accounts and appointments.',
            },
            {
              term: 'Amazon Web Services (Montréal region, Canada)',
              text: 'Stores photos, screenshots and encrypted backups, and sends our emails.',
            },
            {
              term: 'Google reCAPTCHA',
              text: 'Checks on the account creation page that you are not a robot. Google receives your IP address and information about your browser and your interaction with the page, and may set cookies, under its own privacy policy.',
            },
            {
              term: 'Google, Apple, Mozilla or Microsoft push services',
              text: 'Deliver push notifications, only if you turn them on. Which one is used depends on your browser. The content is encrypted so that the service can’t read it.',
            },
          ],
        },
        'We never sell or rent your information. We may disclose it without your consent only where the law requires or allows it, for example under a court order.',
      ],
    },
    {
      id: 'location',
      title: 'Where it is kept',
      blocks: [
        'The site, its database, photos and backups are hosted in Canada, possibly outside Québec.',
        'Some information may be processed outside Canada, particularly in the United States: what Google reCAPTCHA receives when you create an account, and the delivery of push notifications if you turn them on. Emails we send you are also kept by your own email provider, wherever it operates. Information held outside Québec is subject to the laws of the place where it is held.',
      ],
    },
    {
      id: 'retention',
      title: 'How long we keep it',
      blocks: [
        {
          terms: [
            {
              term: 'Account, profile and appointments',
              text: 'For as long as you have an account or are a client, then for as long as needed for our legal obligations. You can ask us to delete them sooner.',
            },
            {
              term: 'Notes and cancellation reasons',
              text: 'With the appointment they belong to, or until you ask us to erase them.',
            },
            {
              term: 'Notifications',
              text: '90 days after you read them, or one year if you don’t. The record that an email or push notification was sent is kept for 30 days.',
            },
            {
              term: 'Push notification registration',
              text: 'Until you turn push off, sign out on that browser, or the push service tells us the registration has ended.',
            },
            { term: 'Sign-in history', text: '90 days.' },
            {
              term: 'Server logs',
              text: 'For a limited time that depends on traffic: the oldest entries are overwritten by new ones.',
            },
            {
              term: 'Problem reports',
              text: 'For as long as they are useful for maintaining the site, or until you ask us to delete them.',
            },
            {
              term: 'Backups',
              text: 'Encrypted backups are kept for about 13 months. Information deleted from the site disappears from them as they expire.',
            },
          ],
        },
        'When you ask us to delete your information, we delete your account and remove your name, contact details, notes and cancellation reasons. We may keep the date, treatments and price of past appointments, without your name, for our records.',
      ],
    },
    {
      id: 'cookies',
      title: 'Cookies and browser storage',
      blocks: [
        'We use only what the site needs to work:',
        {
          list: [
            'Our sign-in service’s cookies, which keep you signed in and secure your session. If you tick “Remember me”, they can last up to 30 days.',
            'Your language and light or dark theme, saved in your browser.',
            'Your booking notes while you are writing them, saved in the browser tab so they aren’t lost when you sign in. They are cleared when the booking is confirmed or the tab is closed.',
          ],
        },
        'Google reCAPTCHA may set its own cookies on the account creation page. You can clear or block cookies in your browser’s settings, but signing in won’t work without them.',
      ],
    },
    {
      id: 'security',
      title: 'How we protect it',
      blocks: [
        'Connections to the site are encrypted, as are our backups. Accounts are locked temporarily after repeated failed sign-ins, team members must use a one-time code to sign in, and access is limited according to each person’s role.',
        'No system is completely secure. If an incident involving your information presents a risk of serious injury, we will notify you and the Commission d’accès à l’information, as the law requires.',
      ],
    },
    {
      id: 'rights',
      title: 'Your rights',
      blocks: [
        'You can ask us to:',
        {
          list: [
            'tell you what information we hold about you, and give you a copy;',
            'correct information that is inaccurate, incomplete or ambiguous;',
            'delete information we no longer need or are not allowed to keep;',
            'send you, or an organization you choose, the computerized information you gave us, in a structured, commonly used format;',
            'stop disseminating your information, where the law provides for it;',
            'explain how your information is used, who has access to it and how long it is kept.',
          ],
        },
        'You can change your name and phone number yourself on your profile, and choose your notifications in their settings. Every notification email also has an unsubscribe link.',
        'For anything else, write to the Privacy Officer at the address below. We will ask for what we need to confirm your identity and answer in writing within 30 days. Access is free; if there is a reasonable charge for a copy, we will tell you first.',
      ],
    },
    {
      id: 'changes',
      title: 'Changes to this policy',
      blocks: [
        'If this policy changes, we will publish the new version here with its date. We will announce significant changes on the site or by email, and ask for your consent again where the law requires it.',
      ],
    },
    {
      id: 'contact',
      title: 'Questions and complaints',
      blocks: [
        'Write to the person responsible for the protection of personal information at the salon with any question, request or complaint. We will look into complaints and reply in writing within 30 days.',
        'If our answer doesn’t satisfy you, you can contact the Commission d’accès à l’information du Québec, at www.cai.gouv.qc.ca.',
      ],
    },
  ],
  contact: { title: 'Contact', role: 'Privacy Officer, Salon Nio Esthétique', email: 'Email' },
} satisfies PrivacyPolicy
