import React from 'react';
import Header from './header/Header';
import Footer from './footer/Footer';
import './Layout.css';

export default function ({ Component }) {
    return (
        <div className='layout-container'>
            <Header />

            <div className='main-content'>
                <Component />
            </div>
            <Footer />
        </div>
    );
}
