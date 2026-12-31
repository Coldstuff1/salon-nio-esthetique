import type { PrivacyPolicy } from './types'

export default {
  intro: [
    'Cette politique explique quels renseignements personnels Salon Nio Esthétique recueille sur ce site, pourquoi, qui peut les voir, combien de temps ils sont conservés et quels choix s’offrent à vous. Elle est rédigée pour répondre aux exigences de la Loi sur la protection des renseignements personnels dans le secteur privé du Québec, modifiée par la Loi 25.',
    'En bref : vos renseignements servent à gérer vos rendez-vous. Nous ne les vendons pas, nous n’affichons aucune publicité et nous n’utilisons aucun outil de mesure d’audience ou de suivi publicitaire.',
  ],
  contents: 'Sur cette page',
  sections: [
    {
      id: 'collection',
      title: 'Ce que nous recueillons',
      blocks: [
        'Vous pouvez consulter les soins, les produits et l’équipe sans compte. Nous recueillons ce qui suit lorsque vous utilisez le reste du site :',
        {
          terms: [
            {
              term: 'Votre compte',
              text: 'Votre nom d’utilisateur, votre nom, votre adresse courriel et votre mot de passe. Le mot de passe est conservé uniquement sous forme hachée : personne au salon ne peut le lire.',
            },
            {
              term: 'Votre profil',
              text: 'Le nom affiché sur vos rendez-vous et, si vous le donnez, votre numéro de téléphone.',
            },
            {
              term: 'Vos rendez-vous',
              text: 'L’esthéticienne, les soins, les produits, les prix, la date et l’heure, et si le rendez-vous a eu lieu, a été annulé ou a été manqué.',
            },
            {
              term: 'Vos remarques (facultatif)',
              text: 'Ce que vous choisissez de nous dire en réservant, comme des allergies, des sensibilités ou des préférences. Il peut s’agir de renseignements sur votre santé ; voyez « Renseignements sur la santé » plus bas.',
            },
            {
              term: 'Les raisons d’annulation (facultatif)',
              text: 'La raison que vous donnez en annulant un rendez-vous, ou celle que donne le salon lorsqu’il annule le vôtre.',
            },
            {
              term: 'Vos notifications',
              text: 'Les notifications qui vous sont envoyées, votre langue et vos réglages de notifications. Si vous activez les notifications poussées, aussi l’adresse et les clés que votre navigateur crée pour les recevoir, et le type de navigateur.',
            },
            {
              term: 'Les signalements de problème',
              text: 'Si vous signalez un problème : votre nom, votre nom d’utilisateur, votre courriel, votre type de compte et votre message, la page où vous étiez, votre navigateur, votre langue et la taille de votre écran, la version du site, et une capture d’écran si vous en joignez une.',
            },
            {
              term: 'Les journaux techniques',
              text: 'L’adresse IP, le navigateur, les pages demandées, les connexions et tentatives de connexion, et les modifications faites en étant connecté. Ils servent au bon fonctionnement et à la sécurité du site.',
            },
          ],
        },
        'La plupart de ces renseignements viennent directement de vous ou de votre utilisation du site. Si vous réservez par téléphone ou en personne, un membre de l’équipe peut inscrire pour vous votre nom, votre numéro de téléphone, votre courriel et vos remarques. Si vous créez ensuite un compte avec la même adresse courriel, ces rendez-vous y sont rattachés une fois l’adresse vérifiée.',
        'Vous payez au salon. Le site ne demande et ne conserve jamais de renseignements de carte de paiement.',
        'Pour les membres de l’équipe, le site contient aussi leurs heures de travail, leurs congés, leurs soins et leurs prix, ainsi que le profil qu’ils choisissent de publier (nom, photo, biographie et lieu de travail).',
      ],
    },
    {
      id: 'use',
      title: 'Pourquoi nous les utilisons',
      blocks: [
        {
          list: [
            'Créer votre compte, vérifier votre adresse courriel et vous connecter.',
            'Prendre, modifier, réaliser et annuler vos rendez-vous, et mettre de côté les produits que vous choisissez.',
            'Adapter les soins aux besoins dont vous nous faites part.',
            'Vous joindre au sujet d’un rendez-vous et vous envoyer confirmations, annulations et rappels.',
            'Répondre à vos questions, à vos demandes et à vos signalements.',
            'Protéger le site contre les robots, la fraude et les intrusions, et corriger les pannes.',
            'Respecter nos obligations légales, comme la tenue des registres comptables et fiscaux.',
          ],
        },
        'Nous n’envoyons aucun courriel promotionnel par le site. Nous ne prenons aucune décision à votre sujet fondée uniquement sur un traitement automatisé, et nous n’utilisons pas vos renseignements pour établir votre profil ou vous localiser.',
      ],
    },
    {
      id: 'health',
      title: 'Renseignements sur la santé',
      blocks: [
        'Le champ de remarques est toujours facultatif. Si vous y mentionnez une allergie, un problème de peau ou un autre renseignement sur votre santé, vous acceptez que nous l’utilisions dans un seul but : préparer et réaliser vos soins de façon sécuritaire. N’y inscrivez que ce qui est utile à cette fin.',
        'Les remarques ne figurent ni dans nos courriels ni dans les notifications poussées. Vous pouvez aussi laisser le champ vide et en parler à votre esthéticienne en personne. Pour faire corriger ou effacer une remarque, écrivez-nous.',
        'Il en va de même pour la raison que vous pouvez donner en annulant : elle est facultative, elle ne figure ni dans nos courriels ni dans nos notifications, et vous n’avez pas à y parler de votre santé. Elle nous sert uniquement à comprendre l’annulation et à gérer notre horaire.',
      ],
    },
    {
      id: 'consent',
      title: 'Votre consentement',
      blocks: [
        'En nous fournissant vos renseignements après avoir été informé·e de cette politique, vous acceptez qu’ils soient utilisés aux fins décrites ici. Un nom et une adresse courriel sont nécessaires pour réserver en ligne ; votre numéro de téléphone, vos remarques et vos raisons d’annulation sont facultatifs.',
        'Vous pouvez retirer votre consentement en tout temps en nous écrivant. Il se peut alors que nous ne puissions pas maintenir votre compte ou vos rendez-vous à venir, et que nous devions conserver certains renseignements lorsque la loi l’exige.',
        'Pour un enfant de moins de 14 ans, le consentement et les renseignements doivent être donnés par un parent ou un tuteur.',
      ],
    },
    {
      id: 'sharing',
      title: 'Qui peut les voir',
      blocks: [
        'Au salon :',
        {
          list: [
            'Votre esthéticienne voit votre nom, vos coordonnées, vos rendez-vous avec elle, vos remarques et les raisons d’annulation.',
            'Toutes les esthéticiennes du salon peuvent chercher une cliente ou un client par nom, courriel ou numéro de téléphone, afin de prendre un rendez-vous à sa place.',
            'Les administrateurs peuvent voir tous les rendez-vous, y compris les raisons d’annulation, et les signalements de problème, et gèrent les comptes et les systèmes du site.',
          ],
        },
        'À l’extérieur du salon, nous faisons appel à ces fournisseurs, uniquement pour ce dont le site a besoin :',
        {
          terms: [
            {
              term: 'Hébergeur (Canada)',
              text: 'Exploite le serveur où se trouvent le site, les comptes et les rendez-vous.',
            },
            {
              term: 'Amazon Web Services (région de Montréal, Canada)',
              text: 'Conserve les photos, les captures d’écran et les sauvegardes chiffrées, et achemine nos courriels.',
            },
            {
              term: 'Google reCAPTCHA',
              text: 'Vérifie, sur la page de création de compte, que vous n’êtes pas un robot. Google reçoit votre adresse IP et des renseignements sur votre navigateur et votre interaction avec la page, et peut déposer des témoins, selon sa propre politique de confidentialité.',
            },
            {
              term: 'Services de notifications poussées de Google, Apple, Mozilla ou Microsoft',
              text: 'Acheminent les notifications poussées, seulement si vous les activez. Le service utilisé dépend de votre navigateur. Le contenu est chiffré de façon que le service ne puisse pas le lire.',
            },
          ],
        },
        'Nous ne vendons ni ne louons jamais vos renseignements. Nous ne pouvons les communiquer sans votre consentement que si la loi l’exige ou le permet, par exemple sur ordonnance d’un tribunal.',
      ],
    },
    {
      id: 'location',
      title: 'Où ils sont conservés',
      blocks: [
        'Le site, sa base de données, les photos et les sauvegardes sont hébergés au Canada, possiblement à l’extérieur du Québec.',
        'Certains renseignements peuvent être traités à l’extérieur du Canada, notamment aux États-Unis : ce que Google reCAPTCHA reçoit lorsque vous créez un compte, et l’acheminement des notifications poussées si vous les activez. Les courriels que nous vous envoyons sont aussi conservés par votre propre fournisseur de messagerie, là où il exerce ses activités. Les renseignements détenus à l’extérieur du Québec sont soumis aux lois de l’endroit où ils se trouvent.',
      ],
    },
    {
      id: 'retention',
      title: 'Combien de temps nous les gardons',
      blocks: [
        {
          terms: [
            {
              term: 'Compte, profil et rendez-vous',
              text: 'Tant que vous avez un compte ou fréquentez le salon, puis aussi longtemps que nos obligations légales le demandent. Vous pouvez nous demander de les supprimer plus tôt.',
            },
            {
              term: 'Remarques et raisons d’annulation',
              text: 'Avec le rendez-vous auquel elles se rapportent, ou jusqu’à ce que vous nous demandiez de les effacer.',
            },
            {
              term: 'Notifications',
              text: '90 jours après leur lecture, ou un an si vous ne les lisez pas. La trace de l’envoi d’un courriel ou d’une notification poussée est gardée 30 jours.',
            },
            {
              term: 'Inscription aux notifications poussées',
              text: 'Jusqu’à ce que vous les désactiviez, que vous vous déconnectiez dans ce navigateur ou que le service de notifications nous indique que l’inscription a pris fin.',
            },
            { term: 'Historique des connexions', text: '90 jours.' },
            {
              term: 'Journaux du serveur',
              text: 'Pour une durée limitée qui dépend de l’achalandage : les entrées les plus anciennes sont remplacées par les nouvelles.',
            },
            {
              term: 'Signalements de problème',
              text: 'Aussi longtemps qu’ils sont utiles à l’entretien du site, ou jusqu’à ce que vous nous demandiez de les supprimer.',
            },
            {
              term: 'Sauvegardes',
              text: 'Les sauvegardes chiffrées sont gardées environ 13 mois. Les renseignements supprimés du site en disparaissent à mesure qu’elles expirent.',
            },
          ],
        },
        'Lorsque vous demandez la suppression de vos renseignements, nous supprimons votre compte et retirons votre nom, vos coordonnées, vos remarques et les raisons d’annulation. Nous pouvons conserver dans nos registres la date, les soins et le prix des rendez-vous passés, sans votre nom.',
      ],
    },
    {
      id: 'cookies',
      title: 'Témoins et stockage du navigateur',
      blocks: [
        'Nous n’utilisons que ce qui est nécessaire au fonctionnement du site :',
        {
          list: [
            'Les témoins (« cookies ») de notre service de connexion, qui vous gardent connecté·e et sécurisent votre session. Si vous cochez « Se souvenir de moi », ils peuvent durer jusqu’à 30 jours.',
            'Votre langue et votre thème clair ou sombre, enregistrés dans votre navigateur.',
            'Vos remarques pendant que vous réservez, gardées dans l’onglet du navigateur pour ne pas être perdues à la connexion. Elles sont effacées lorsque la réservation est confirmée ou l’onglet fermé.',
          ],
        },
        'Google reCAPTCHA peut déposer ses propres témoins sur la page de création de compte. Vous pouvez effacer ou bloquer les témoins dans les réglages de votre navigateur, mais la connexion ne fonctionnera pas sans eux.',
      ],
    },
    {
      id: 'security',
      title: 'Comment nous les protégeons',
      blocks: [
        'Les connexions au site sont chiffrées, tout comme nos sauvegardes. Un compte est verrouillé temporairement après plusieurs échecs de connexion, les membres de l’équipe doivent utiliser un code à usage unique pour se connecter, et l’accès est limité selon le rôle de chaque personne.',
        'Aucun système n’est entièrement sûr. Si un incident touchant vos renseignements présente un risque de préjudice sérieux, nous vous en aviserons, ainsi que la Commission d’accès à l’information, comme la loi l’exige.',
      ],
    },
    {
      id: 'rights',
      title: 'Vos droits',
      blocks: [
        'Vous pouvez nous demander :',
        {
          list: [
            'de vous dire quels renseignements nous détenons à votre sujet et de vous en remettre une copie ;',
            'de corriger des renseignements inexacts, incomplets ou équivoques ;',
            'de supprimer des renseignements dont nous n’avons plus besoin ou que nous n’avons pas le droit de conserver ;',
            'de vous transmettre, ou de transmettre à un organisme de votre choix, les renseignements informatisés que vous nous avez fournis, dans un format structuré et couramment utilisé ;',
            'de cesser de diffuser vos renseignements, dans les cas prévus par la loi ;',
            'de vous expliquer comment vos renseignements sont utilisés, qui y a accès et combien de temps ils sont conservés.',
          ],
        },
        'Vous pouvez modifier vous-même votre nom et votre numéro de téléphone dans votre profil, et choisir vos notifications dans leurs réglages. Chaque courriel de notification contient aussi un lien de désabonnement.',
        'Pour toute autre demande, écrivez à la personne responsable à l’adresse ci-dessous. Nous vous demanderons ce qu’il faut pour confirmer votre identité et vous répondrons par écrit dans les 30 jours. L’accès est gratuit ; si des frais raisonnables s’appliquent à une copie, nous vous en informerons d’abord.',
      ],
    },
    {
      id: 'changes',
      title: 'Modifications de cette politique',
      blocks: [
        'Si cette politique change, nous publierons la nouvelle version ici, avec sa date. Nous annoncerons les changements importants sur le site ou par courriel, et vous demanderons de nouveau votre consentement lorsque la loi l’exige.',
      ],
    },
    {
      id: 'contact',
      title: 'Questions et plaintes',
      blocks: [
        'Pour toute question, demande ou plainte, écrivez à la personne responsable de la protection des renseignements personnels au salon. Nous examinerons les plaintes et y répondrons par écrit dans les 30 jours.',
        'Si notre réponse ne vous satisfait pas, vous pouvez vous adresser à la Commission d’accès à l’information du Québec, au www.cai.gouv.qc.ca.',
      ],
    },
  ],
  contact: {
    title: 'Coordonnées',
    role: 'Responsable de la protection des renseignements personnels, Salon Nio Esthétique',
    email: 'Courriel',
  },
} satisfies PrivacyPolicy
