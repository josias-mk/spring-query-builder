import { defineConfig } from 'vitepress'

const search = {
  provider: 'local',
  options: {
    locales: {
      fr: {
        translations: {
          button: { buttonText: 'Rechercher', buttonAriaLabel: 'Rechercher' },
          modal: {
            noResultsText: 'Aucun résultat pour',
            resetButtonTitle: 'Effacer la recherche',
            footer: { selectText: 'choisir', navigateText: 'naviguer', closeText: 'fermer' },
          },
        },
      },
    },
  },
} as const

function concept(lang: 'fr' | 'en', text: string, page: string, jpa: string, jooq: string) {
  return {
    text,
    link: `/${lang}/${page}`,
    collapsed: true,
    items: [
      { text: jpa, link: `/${lang}/${page}-jpa` },
      { text: jooq, link: `/${lang}/${page}-jooq` },
    ],
  }
}

function nested(parent: ReturnType<typeof concept>, ...children: object[]) {
  return { ...parent, items: [...parent.items, ...children] }
}

const en = (text: string, page: string) => concept('en', text, page, 'With JPA', 'With jOOQ')
const fr = (text: string, page: string) => concept('fr', text, page, 'Avec JPA', 'Avec jOOQ')

export default defineConfig({
  title: 'Spring Query Builder',
  cleanUrls: true,
  base: '/spring-query-builder/',
  themeConfig: { search },
  locales: {
    root: {
      label: 'English',
      lang: 'en-US',
      link: '/en/',
    },
    en: {
      label: 'English',
      lang: 'en-US',
      link: '/en/',
      description: 'Reads what the client asks for in the URL, rejects what is not allowed, and returns a standard Spring Data or jOOQ condition and sort.',
      themeConfig: {
        sidebar: [
          {
            text: 'Start',
            items: [
              { text: 'What the library does', link: '/en/' },
              en('Step by step', 'start'),
              en('Complete example', 'example'),
              { text: 'The example model', link: '/en/model' },
            ],
          },
          nested(
            en('Declaration', 'declare'),
            { text: 'Exceptions', link: '/en/validate' },
            { text: 'Ignore unknown parameters', link: '/en/ignore-unknown' },
          ),
          {
            text: 'Filters',
            collapsed: true,
            items: [
              { text: 'Filter by a field', link: '/en/filters' },
              en('Write your own filter', 'custom-filters'),
              { text: 'Turn on a Hibernate filter (JPA only)', link: '/en/hibernate-filter' },
            ],
          },
          en('Sorts', 'sorts'),
          {
            text: 'Include',
            collapsed: true,
            items: [
              en('Relations', 'relations'),
              {
                text: 'Computations',
                collapsed: true,
                items: [
                  en('A value per row', 'computations'),
                  en('A value per element of a relation', 'computations-relations'),
                ],
              },
            ],
          },
          en('Columns', 'columns'),
          nested(en('Execute the query', 'execute'), en('Sums and groupings', 'totals')),
          { text: 'Describe the API (OpenAPI)', link: '/en/openapi' },
        ],
      },
    },
    fr: {
      label: 'Français',
      lang: 'fr-FR',
      link: '/fr/',
      description: "Lit dans l'URL ce que le client demande, refuse ce qui n'est pas permis, et rend une condition et un tri standard de Spring Data ou de jOOQ.",
      themeConfig: {
        outline: { label: 'Sur cette page' },
        docFooter: { prev: 'Page précédente', next: 'Page suivante' },
        sidebarMenuLabel: 'Menu',
        returnToTopLabel: 'Retour en haut',
        darkModeSwitchLabel: 'Thème',
        langMenuLabel: 'Langue',
        sidebar: [
          {
            text: 'Démarrer',
            items: [
              { text: 'Ce que fait la bibliothèque', link: '/fr/' },
              fr('Pas à pas', 'start'),
              fr('Exemple complet', 'example'),
              { text: "Le modèle de l'exemple", link: '/fr/model' },
            ],
          },
          nested(
            fr('Déclaration', 'declare'),
            { text: 'Exceptions', link: '/fr/validate' },
            { text: 'Ignorer les paramètres inconnus', link: '/fr/ignore-unknown' },
          ),
          {
            text: 'Filtres',
            collapsed: true,
            items: [
              { text: 'Filtrer par un champ', link: '/fr/filters' },
              fr('Écrire ton propre filtre', 'custom-filters'),
              { text: 'Allumer un filtre Hibernate (JPA seulement)', link: '/fr/hibernate-filter' },
            ],
          },
          fr('Tris', 'sorts'),
          {
            text: 'Include',
            collapsed: true,
            items: [
              fr('Relations', 'relations'),
              {
                text: 'Calculs',
                collapsed: true,
                items: [
                  fr('Une valeur par ligne', 'computations'),
                  fr("Une valeur par élément d'une relation", 'computations-relations'),
                ],
              },
            ],
          },
          fr('Colonnes', 'columns'),
          nested(fr('Exécuter la requête', 'execute'), fr('Sommes et regroupements', 'totals')),
          { text: "Décrire l'API (OpenAPI)", link: '/fr/openapi' },
        ],
      },
    },
  },
})
