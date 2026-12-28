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
}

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
  skills: [], experience: [emptyExperience()], education: [emptyEducation()], projects: [], certifications: []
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
  certifications: ['AWS Certified Solutions Architect - Associate (2023)', 'Certified Kubernetes Application Developer (CKAD)']
});
