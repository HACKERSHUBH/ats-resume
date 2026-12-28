export interface Experience {
  role: string;
  company: string;
  location: string;
  startDate: string;
  endDate: string;
  bullets: string[];
}

export interface Education {
  degree: string;
  institution: string;
  location: string;
  startDate: string;
  endDate: string;
  grade: string;
}

export interface Project {
  name: string;
  link: string;
  technologies: string;
  bullets: string[];
}

export type SectionKey = 'summary' | 'skills' | 'experience' | 'projects' | 'education' | 'certifications';

export const SECTION_LABELS: Record<SectionKey, string> = {
  summary: 'PROFESSIONAL SUMMARY', skills: 'SKILLS', experience: 'PROFESSIONAL EXPERIENCE',
  projects: 'PROJECTS', education: 'EDUCATION', certifications: 'CERTIFICATIONS'
};

export const DEFAULT_ORDER: SectionKey[] = ['summary', 'skills', 'experience', 'projects', 'education', 'certifications'];

export interface SkillGroup {
  category: string;
  items: string[];
}

export interface Layout {
  fontFamily: string;
  fontSize: number;
  margin: number;
  lineHeight: number;
  paragraphSpacing: number;
  sectionSpacing: number;
  headerAlign: 'center' | 'left';
  bodyAlign: 'left' | 'justify';
  skillsStyle: 'inline' | 'stacked';
  skillSpaceAbove: number;
  skillSpaceBelow: number;
}

export const defaultLayout = (): Layout => ({
  fontFamily: 'Calibri', fontSize: 10.5, margin: 0.6, lineHeight: 1.15, paragraphSpacing: 2, sectionSpacing: 8,
  headerAlign: 'center', bodyAlign: 'left', skillsStyle: 'inline', skillSpaceAbove: 2, skillSpaceBelow: 0
});

export const LAYOUT_PRESETS: Record<string, Partial<Layout>> = {
  Compact: { fontSize: 10, margin: 0.5, lineHeight: 1.05, paragraphSpacing: 1, sectionSpacing: 6, skillSpaceAbove: 1 },
  Balanced: { fontSize: 10.5, margin: 0.6, lineHeight: 1.15, paragraphSpacing: 2, sectionSpacing: 8, skillSpaceAbove: 2 },
  Spacious: { fontSize: 11, margin: 0.8, lineHeight: 1.3, paragraphSpacing: 4, sectionSpacing: 12, skillSpaceAbove: 4 }
};

export const ATS_FONTS = ['Calibri', 'Arial', 'Helvetica', 'Garamond', 'Georgia', 'Cambria', 'Times New Roman'];

export interface Correction {
  path: string;
  offset: number;
  length: number;
  original: string;
  replacement: string;
  message: string;
  type: 'spelling' | 'grammar';
}

export interface Resume {
  fullName: string;
  title: string;
  email: string;
  phone: string;
  location: string;
  linkedin: string;
  website: string;
  summary: string;
  skills: string[];
  experience: Experience[];
  education: Education[];
  projects: Project[];
  certifications: string[];
  sectionOrder: SectionKey[];
  skillGroups: SkillGroup[];
  layout: Layout;
}

export function normalizeResume(r: Partial<Resume>): Resume {
  const base = { ...emptyResume(), ...r } as Resume;
  base.layout = { ...defaultLayout(), ...(r.layout ?? {}) };
  const order = (r.sectionOrder ?? []).filter(s => DEFAULT_ORDER.includes(s));
  base.sectionOrder = [...new Set([...order, ...DEFAULT_ORDER])];
  if (!r.skillGroups?.length) base.skillGroups = r.skills?.length ? [{ category: '', items: [...r.skills] }] : [{ category: '', items: [] }];
  return base;
}

export const flattenSkills = (groups: SkillGroup[]) =>
  [...new Set(groups.flatMap(g => g.items.map(i => i.trim()).filter(Boolean)))];

export interface Suggestion {
  severity: 'high' | 'medium' | 'low' | 'info';
  category: string;
  message: string;
}

export interface AtsReport {
  overallScore: number;
  verdict: string;
  breakdown: Record<string, number>;
  matchedSkills: string[];
  missingSkills: string[];
  matchedKeywords: string[];
  missingKeywords: string[];
  detectedJobTitle: string;
  wordCount: number;
  suggestions: Suggestion[];
}

export interface TailorResponse {
  resume: Resume;
  before: AtsReport;
  after: AtsReport;
  changes: string[];
  aiUsed: boolean;
}

export interface ParseResponse {
  text: string;
  resume: Resume;
}

export const emptyExperience = (): Experience => ({ role: '', company: '', location: '', startDate: '', endDate: '', bullets: [''] });
export const emptyEducation = (): Education => ({ degree: '', institution: '', location: '', startDate: '', endDate: '', grade: '' });
export const emptyProject = (): Project => ({ name: '', link: '', technologies: '', bullets: [''] });

export const emptyResume = (): Resume => ({
  fullName: '', title: '', email: '', phone: '', location: '', linkedin: '', website: '', summary: '',
  skills: [], experience: [emptyExperience()], education: [emptyEducation()], projects: [], certifications: [],
  sectionOrder: [...DEFAULT_ORDER], skillGroups: [{ category: '', items: [] }], layout: defaultLayout()
});

export const sampleResume = (): Resume => ({
  fullName: 'Alex Morgan',
  title: 'Senior Software Engineer',
  email: 'alex.morgan@email.com',
  phone: '+1 (555) 234-5678',
  location: 'Austin, TX',
  linkedin: 'linkedin.com/in/alexmorgan',
  website: 'github.com/alexmorgan',
  summary: 'Senior Software Engineer with 7+ years of experience designing and delivering cloud-native microservices using Java, Spring Boot and AWS. Proven record of improving system performance, reducing infrastructure cost and mentoring engineering teams in Agile environments.',
  skills: ['Java', 'Spring Boot', 'Microservices', 'REST APIs', 'Angular', 'TypeScript', 'Kafka', 'PostgreSQL', 'Docker', 'Kubernetes', 'AWS', 'CI/CD', 'JUnit', 'Agile'],
  experience: [
    {
      role: 'Senior Software Engineer', company: 'Globex Corporation', location: 'Austin, TX', startDate: 'Mar 2021', endDate: 'Present',
      bullets: [
        'Architected 12 Spring Boot microservices on AWS EKS processing 3M+ transactions per day with 99.95% uptime',
        'Reduced API latency by 45% by introducing Redis caching and optimizing PostgreSQL queries',
        'Led migration of CI/CD pipelines to GitHub Actions, cutting release time from 2 days to 3 hours',
        'Mentored 5 engineers through code reviews and design sessions, improving sprint velocity by 20%'
      ]
    },
    {
      role: 'Software Engineer', company: 'Initech Solutions', location: 'Dallas, TX', startDate: 'Jun 2018', endDate: 'Feb 2021',
      bullets: [
        'Developed REST APIs and Angular dashboards used by 40,000+ customers',
        'Implemented Kafka-based event streaming that eliminated 30% of nightly batch jobs',
        'Increased unit test coverage from 55% to 85% using JUnit and Mockito'
      ]
    }
  ],
  education: [{ degree: 'B.S. Computer Science', institution: 'University of Texas at Dallas', location: 'Dallas, TX', startDate: '2014', endDate: '2018', grade: 'GPA: 3.7/4.0' }],
  projects: [{ name: 'Open Source Rate Limiter', link: 'github.com/alexmorgan/rate-limiter', technologies: 'Java, Redis', bullets: ['Built a distributed token-bucket rate limiter adopted by 300+ GitHub users'] }],
  certifications: ['AWS Certified Solutions Architect - Associate (2023)', 'Certified Kubernetes Application Developer (CKAD)'],
  sectionOrder: [...DEFAULT_ORDER],
  skillGroups: [
    { category: 'Languages & Frameworks', items: ['Java', 'Spring Boot', 'Angular', 'TypeScript', 'REST APIs'] },
    { category: 'Cloud & DevOps', items: ['AWS', 'Docker', 'Kubernetes', 'CI/CD'] },
    { category: 'Data & Messaging', items: ['Kafka', 'PostgreSQL'] },
    { category: 'Practices', items: ['Microservices', 'JUnit', 'Agile'] }
  ],
  layout: defaultLayout()
});
