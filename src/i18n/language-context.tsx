import { createContext, useContext, useEffect, useState, type ReactNode } from 'react';

import { loadLanguagePreference, setLanguagePreference, type LanguagePreference } from './index';

type LanguageContextValue = {
  preference: LanguagePreference;
  setPreference: (pref: LanguagePreference) => void;
};

const LanguageContext = createContext<LanguageContextValue | null>(null);

export function LanguageProvider({ children }: { children: ReactNode }) {
  const [preference, setPref] = useState<LanguagePreference>('system');

  useEffect(() => {
    loadLanguagePreference().then(setPref);
  }, []);

  const setPreference = (pref: LanguagePreference) => {
    setPref(pref);
    setLanguagePreference(pref);
  };

  return (
    <LanguageContext.Provider value={{ preference, setPreference }}>
      {children}
    </LanguageContext.Provider>
  );
}

export function useLanguage() {
  const value = useContext(LanguageContext);
  if (!value) throw new Error('useLanguage must be used inside LanguageProvider');
  return value;
}
