-- İkinci demo kullanıcının (users.users id=2) cüzdanı ve açılış hareketi.
insert into wallets (user_id, wallet_number, balance, currency)
values (2, 'TR33 0006 1000 0000 9876 5432 10', 1000.00, 'TRY');

insert into wallet_transactions (wallet_id, type, amount, balance_after, description)
select id, 'OPENING', balance, balance, 'Açılış bakiyesi' from wallets where user_id = 2;
