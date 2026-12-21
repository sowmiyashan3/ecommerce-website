import React from 'react';
import { Truck, RotateCcw, ShieldCheck, Heart } from 'lucide-react';
import { Logo } from './Header';

const footerLinks = {
  Shop: ['All Departments', 'Trending Products', 'New Arrivals'],
  Help: ['Track Orders', 'Returns', 'Contact Us'],
  Account: ['Sign In', 'Register', 'My Account'],
  About: ['About T-mart', 'Careers', 'Sustainability'],
};

const perks = [
  { icon: Truck, title: 'Free delivery', text: 'On every order', tint: 'bg-mint-100 text-mint-600' },
  { icon: RotateCcw, title: 'Easy returns', text: 'Within 90 days', tint: 'bg-peach-100 text-peach-600' },
  { icon: ShieldCheck, title: 'Secure checkout', text: 'Your data stays safe', tint: 'bg-sky-100 text-lavender-600' },
];

const Footer = () => (
  <footer className="mt-16 border-t border-lavender-100 bg-gradient-to-b from-lavender-50 to-blush-50">
    <div className="page-container py-12">
      {/* Perks */}
      <div className="mb-12 grid gap-4 sm:grid-cols-3">
        {perks.map(({ icon: Icon, title, text, tint }) => (
          <div key={title} className="flex items-center gap-3 rounded-3xl bg-white/70 p-4">
            <span className={`flex h-11 w-11 items-center justify-center rounded-2xl ${tint}`}>
              <Icon size={20} />
            </span>
            <div>
              <p className="font-bold text-ink-900">{title}</p>
              <p className="text-sm text-ink-500">{text}</p>
            </div>
          </div>
        ))}
      </div>

      <div className="grid gap-10 md:grid-cols-6">
        <div className="md:col-span-2">
          <Logo />
          <p className="mt-3 max-w-xs text-sm leading-relaxed text-ink-500">
            Everyday essentials, gadgets and little joys, delivered with care.
          </p>
        </div>

        {Object.entries(footerLinks).map(([heading, links]) => (
          <div key={heading}>
            <h4 className="mb-3 text-sm font-extrabold uppercase tracking-wider text-ink-900">{heading}</h4>
            <ul className="space-y-2 text-sm">
              {links.map((link) => (
                <li key={link}>
                  <button className="text-ink-500 transition hover:text-lavender-600">{link}</button>
                </li>
              ))}
            </ul>
          </div>
        ))}
      </div>

      <div className="mt-10 flex flex-col items-center justify-between gap-2 border-t border-lavender-100 pt-6 text-sm text-ink-500 sm:flex-row">
        <p>© 2026 T-mart. All rights reserved.</p>
        <p className="flex items-center gap-1">
          Made with <Heart size={14} className="fill-blush-400 text-blush-400" /> for happy shoppers
        </p>
      </div>
    </div>
  </footer>
);

export default Footer;
