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
      description: 'Reads what the client asks for in the URL, rejects what is not declared, and returns a standard Spring Data condition and sort.',
      themeConfig: {
        sidebar: [
          {
            text: 'Documentation',
            items: [
              { text: 'What the library does', link: '/en/' },
              { text: 'A complete example', link: '/en/example' },
              { text: 'Spring MVC', link: '/en/spring-mvc' },
              { text: 'Declare what the URL may ask', link: '/en/declare' },
              { text: 'Execute with Spring Data', link: '/en/execute' },
              { text: 'Validate what the client sends', link: '/en/validate' },
              { text: 'Another database', link: '/en/other-database' },
            ],
          },
        ],
      },
    },
    fr: {
      label: 'Français',
      lang: 'fr-FR',
      link: '/fr/',
      description: "Lit dans l'URL ce que le client demande, refuse ce qui n'est pas déclaré, et rend une condition et un tri standard de Spring Data.",
      themeConfig: {
        outline: { label: 'Sur cette page' },
        docFooter: { prev: 'Page précédente', next: 'Page suivante' },
        sidebarMenuLabel: 'Menu',
        returnToTopLabel: 'Retour en haut',
        darkModeSwitchLabel: 'Thème',
        langMenuLabel: 'Langue',
        sidebar: [
          {
            text: 'Documentation',
            items: [
              { text: 'Ce que fait la bibliothèque', link: '/fr/' },
              { text: 'Un exemple complet', link: '/fr/example' },
              { text: 'Spring MVC', link: '/fr/spring-mvc' },
              { text: "Déclarer ce que l'URL peut demander", link: '/fr/declare' },
              { text: 'Exécuter avec Spring Data', link: '/fr/execute' },
              { text: 'Valider ce que le client envoie', link: '/fr/validate' },
              { text: 'Une autre base', link: '/fr/other-database' },
            ],
          },
        ],
      },
    },
  },
})
