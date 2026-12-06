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
    collapsed: false,
    items: [
      { text: jpa, link: `/${lang}/${page}-jpa` },
      { text: jooq, link: `/${lang}/${page}-jooq` },
    ],
  }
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
              en('Getting started in six steps', 'start'),
              en('Complete example', 'example'),
            ],
          },
          en('What the URL may ask', 'declare'),
          {
            text: 'Filters',
            items: [
              { text: 'Filter by a field', link: '/en/filters' },
              en('Write your own filter', 'custom-filters'),
              { text: 'Turn on a Hibernate filter (JPA only)', link: '/en/hibernate-filter' },
            ],
          },
          en('Sorts', 'sorts'),
          en('Relations', 'relations'),
          en('Columns', 'columns'),
          {
            text: 'Computations',
            items: [
              en('A value per row', 'computations'),
              en('A value per element of a relation', 'computations-relations'),
            ],
          },
          en('Execute the query', 'execute'),
          en('Sums and groupings', 'totals'),
          { text: 'Describe the API (OpenAPI)', link: '/en/openapi' },
          {
            text: 'Errors',
            items: [
              { text: 'Errors 400 and 422', link: '/en/validate' },
              { text: 'Ignore unknown parameters', link: '/en/ignore-unknown' },
            ],
          },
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
              fr('Démarrer en six étapes', 'start'),
              fr('Exemple complet', 'example'),
            ],
          },
          fr("Ce que l'URL peut demander", 'declare'),
          {
            text: 'Filtres',
            items: [
              { text: 'Filtrer par un champ', link: '/fr/filters' },
              fr('Écrire ton propre filtre', 'custom-filters'),
              { text: 'Allumer un filtre Hibernate (JPA seulement)', link: '/fr/hibernate-filter' },
            ],
          },
          fr('Tris', 'sorts'),
          fr('Relations', 'relations'),
          fr('Colonnes', 'columns'),
          {
            text: 'Calculs',
            items: [
              fr('Une valeur par ligne', 'computations'),
              fr("Une valeur par élément d'une relation", 'computations-relations'),
            ],
          },
          fr('Exécuter la requête', 'execute'),
          fr('Sommes et regroupements', 'totals'),
          { text: "Décrire l'API (OpenAPI)", link: '/fr/openapi' },
          {
            text: 'Erreurs',
            items: [
              { text: 'Erreurs 400 et 422', link: '/fr/validate' },
              { text: 'Ignorer les paramètres inconnus', link: '/fr/ignore-unknown' },
            ],
          },
        ],
      },
    },
  },
})
