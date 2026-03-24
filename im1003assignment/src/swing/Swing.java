package swing;

import java.awt.*;
import java.awt.event.*;
import java.awt.image.*;
import java.io.*;

import javax.imageio.*;
import javax.swing.*;
import javax.swing.border.*;
import javax.swing.text.*;

import util.DefaultListener;

import java.util.*;

public final class Swing
{
	private static void print(JTextPane textpane,String html)
	{
		textpane.setContentType("text/html");
		textpane.setText(html);
	}
	private static JTextPane newtextdisplay()
	{
		JTextPane disp=new JTextPane();
		disp.setFocusable(false);	// make not focusable (and not editable)
		disp.setBackground(null);	// make transparent
		DefaultCaret caret=new DefaultCaret();
		caret.setUpdatePolicy(DefaultCaret.NEVER_UPDATE);
		disp.setCaret(caret);		// stop scrollpane from tracking the caret in (disp)
		return disp;
	}
	private final Dimension winsize=new Dimension(840,770);
	private final int cellwidth=49;
	private final int cellspacing=4;
	private final int statusheight=70;
	private final int dbgheight=35;
	private final int boxwidth=cellwidth+cellspacing;
	private final Dimension boxsize=new Dimension(boxwidth,boxwidth);
	private final Dimension cellsize=new Dimension(cellwidth,cellwidth);
	private final JFrame win=new JFrame("Hop & Grab");
	private final JPanel game=new JPanel();
	private final JPanel board=new JPanel();
	private final JPanel control=new JPanel();
	private final JTextField inputn=new JTextField(7);
	private final JTextPane status=newtextdisplay();
	private final JTextPane dbg=newtextdisplay();
	private final JPanel meeple1=new JPanel();
	private final JPanel meeple2=new JPanel();
	private final JComponent player1,player2;
	private JPanel[][] cells;
	private int n=6;
	private int p1,q1,p2,q2;
	private int p1pts=0, p2pts=0;
	private int ptsonboard=0;
	private boolean isPlayer1Turn = true;
	private int movesLeft;
	
	//Move state
	private class MoveState
	{
		int x, y;
	    int prevX, prevY;
	    int ptsCollected;
	    boolean isPlayer1Turn;
	    int movesLeft;
	    
	    MoveState(int x, int y, int prevX, int prevY, int points, boolean isPlayer1Turn, int movesLeft) {
	        this.x = x; this.y = y;
	        this.prevX = prevX; this.prevY = prevY;
	        this.ptsCollected = points;
	        this.isPlayer1Turn = isPlayer1Turn;
	        this.movesLeft = movesLeft;
	    }    
	}
	private ArrayList<MoveState> history = new ArrayList<>();
	private int currentState = 0;
	
	public Swing()
	{
		// Make window //
		win.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
		win.setPreferredSize(winsize);
		// Make game in a scroll-pane //
		win.add(new JScrollPane(game));
		game.setFocusable(true);	// make (game) have the initial input focus
		game.setLayout(new GridBagLayout());
		GridBagConstraints gbc=new GridBagConstraints();
		gbc.ipadx=6;	// inner padding horizontal 3px on both sides
		gbc.ipady=6;	// inner padding vertical 3px on both sides
		gbc.gridx=1;	// grid position column 1
		gbc.gridy=1;	// grid position row 1
		// Add board //
		game.add(board,gbc);	// add (board) to (game) according to (gbc)
		gbc.gridy++;
		// Add control //
		control.setLayout(new GridBagLayout());
		{
			GridBagConstraints gbc2=new GridBagConstraints();
			gbc2.gridx=1;
			gbc2.gridy=1;
			// Undo button //
			JButton undo=new JButton("Undo");
			control.add(undo,gbc2);
			gbc2.gridx++;
			undo.addActionListener(
				new DefaultListener()
				{
					public void actionPerformed(ActionEvent e)
					{
						undo();
					}
				}
			);
			// Space //
			control.add(new JLabel("   "),gbc2);
			gbc2.gridx++;
			// Redo button //
			JButton redo=new JButton("Redo");
			control.add(redo,gbc2);
			gbc2.gridx++;
			redo.addActionListener(
				new DefaultListener()
				{
					public void actionPerformed(ActionEvent e)
					{
						redo();
					}
				}
			);
			// Space //
			control.add(new JLabel("   "),gbc2);
			gbc2.gridx++;			
			// Input board size //
			control.add(new JLabel("Board size:   "),gbc2);
			gbc2.gridx++;
			inputn.setText(""+n);
			control.add(inputn,gbc2);
			gbc2.gridx++;
			// Space //
			control.add(new JLabel("   "),gbc2);
			gbc2.gridx++;
			// Go button //
			JButton go=new JButton("Go!");
			control.add(go,gbc2);
			gbc2.gridx++;
			go.addActionListener(
				new DefaultListener()
				{
					public void actionPerformed(ActionEvent e)
					{
						init();
					}
				}
			);
		}
		game.add(control,gbc);
		gbc.gridy++;
		// Add status //
		game.add(status,gbc);
		gbc.gridy++;
		// Add dbg //
		game.add(dbg,gbc);
		gbc.gridy++;
		// Display window //
		win.pack();	// packs the contents of (win)
		win.setVisible(true);
		// Get cross icon - Player 1 //
		player1=new JLabel("<html><div style='font-size: 42; color: #f0f;'>❌</div></html>");
		player1.setBorder(BorderFactory.createEmptyBorder(-7,-1,0,-1));	// to crop
		
		// Get circle icon - Player 2 //
		player2=new JLabel("<html><div style='font-size: 42; color: #f0f;'>⭕</div></html>");
		player2.setBorder(BorderFactory.createEmptyBorder(-7,-1,0,-1));	// to crop
		
		// Make meeple //
		meeple1.setBackground(null);
		meeple2.setBackground(null);
		meeple1.add(player1);
		meeple2.add(player2);
		
		setupKeyboardDispatcher();
		
		// Init //
		init();
		// Remove focus on click outside the board and control //
		Toolkit.getDefaultToolkit().addAWTEventListener(
			new AWTEventListener()
			{
				public void eventDispatched(AWTEvent e)
				{
					if( e instanceof MouseEvent && e.getID()==MouseEvent.MOUSE_PRESSED )
					{
						Object src=e.getSource();
						if( src instanceof Component )
						{
							Component component=(Component)src;
							boolean clickboard=board.isAncestorOf(component);
							//boolean clickcontrol=control.isAncestorOf(component);
							//print(dbg,"clicked on "+(clickboard?"board":clickcontrol?"control":"something else"));
							if( clickboard || control.isAncestorOf(component) ) return;
							game.requestFocus();
						}
					}
				}
			}
		,AWTEvent.MOUSE_EVENT_MASK);
		// Make key listener //
		KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(
			new KeyEventDispatcher()
			{
				public boolean dispatchKeyEvent(KeyEvent e)
				{
					Component component=e.getComponent();	// usually the currently focused component
					int code=e.getKeyCode();
					int mod=e.getModifiersEx();
					boolean ctrl=0<(mod&KeyEvent.CTRL_DOWN_MASK);
					boolean shift=0<(mod&KeyEvent.SHIFT_DOWN_MASK);
					boolean alt=0<(mod&KeyEvent.ALT_DOWN_MASK);
					String key=(ctrl?"ctrl ":"")+(shift?"shift ":"")+(alt?"alt ":"")+code;
					//print(dbg,"pressed "+key);
					if( e.getID()==KeyEvent.KEY_PRESSED )
					{
						// Control keys //
						if( key.equals("ctrl 78") ) init();	// initializes on Ctrl+N
						// undo (Ctrl + Z)
						if( key.equals("ctrl 90") ) undo();
						// redo (Ctrl + Y)
						if( key.equals("ctrl 89") ) redo();
						if( control.isAncestorOf(component) )
						{
							if( key.equals("27") ) game.requestFocus();	// to remove focus from form elements
							if( key.equals("10") ) init();	// initalizes on Enter within (control)
							if( ( code==38 || code==40 ) && component instanceof JTextField ) return true;	// gobbles up/down keys in JTextField
							return false;	// do not process key
						}
						// Game keys //
						int dx=0;
						int dy=0;
						if( !ctrl && !shift && !alt )
						{
							if( code==37 ) dy=-1;
							if( code==38 ) dx=-1;
							if( code==39 ) dy=1;
							if( code==40 ) dx=1;
							if( dx!=0 || dy!=0 )
							{
								move(dx,dy);
								//print(status,"<div style='text-align: left;'>Moved by ("+dx+","+dy+")</div>");
								return true;
							}
						}
					}
					return false;	// do not process key
				}
			}
		);
	}
	private void init()
	{
		// Get board size //
		try { 
			int inputVal=Integer.parseInt(inputn.getText()); 
			//Check that n>=4 and even
			if (inputVal>=4 && inputVal%2==0) { n = inputVal; }
			else {
				//Set input as previous valid input
				inputn.setText("" + n);
				//Error message
				print(status, "<div style='color: red; text-align: center;'>" + 
				"Invalid size! Must be an <b>even number ≥ 4</b>.</div>");
				return;
			}
		} 
		catch(NumberFormatException e) {
			inputn.setText("" + n);
			return;	
		}
		
		//Initial game state
		history.clear();
		currentState=0;
		p1pts = 0; 
		p2pts = 0;
		isPlayer1Turn = true;
		print(status,"<div style='text-align: center;'><b>Player 1's turn!</b><br>Press an arrow key or click a cell to <i>move</i>!</div>");
		movesLeft = 1;
		Random rand = new Random();
		
		// Make board //
		cells=new JPanel[n][n];
		board.removeAll();
		board.setLayout(new GridBagLayout());
		board.setBackground(Color.black);
		GridBagConstraints gbc=new GridBagConstraints();
		gbc.ipadx=2;
		gbc.ipady=2;
		ptsonboard = 0;
		for(int a=0;a<n;a++) for(int s=0;s<n;s++)
		{
			// Make board cell //
			JPanel cell=new JPanel();
			cells[a][s]=cell;
			cell.setMinimumSize(cellsize);
			cell.setPreferredSize(cellsize);
			cell.setBackground(null);
			cell.setLayout(new GridBagLayout());
			JPanel box=new JPanel();
			box.setPreferredSize(boxsize);
			box.setLayout(new GridBagLayout());
			box.setBorder(new BevelBorder(BevelBorder.LOWERED));
			box.add(cell);	// put the (cell) into a bigger (box) to make cell spacing and borders
			gbc.gridx=s;
			gbc.gridy=a;
			board.add(box,gbc);
			box.setBackground( a%2==s%2 ? Color.white : Color.black );
			
			//Add random integers from 1 to 5//
			if (cells[a][s]!=cells[0][0] && cells[a][s]!=cells[n-1][n-1]){
				int val = rand.nextInt(5) + 1; // Generates 1 to 5
	            JLabel num = new JLabel("" + val);
	            num.setFont(new Font("Arial", Font.BOLD, 20));
	            cell.add(num);
	            ptsonboard++;
			}
			
			// Make mouse listener for board cell //
			final int x=a,y=s;	// needed because we cannot use (a),(s) inside the new DefaultListener
			box.addMouseListener(
				new DefaultListener()
				{
					public void mousePressed(MouseEvent e)
					{
						if( e.getButton()==1 )
						{	
							jump(x,y);
							game.requestFocus();	// to remove focus from form elements
						}
					}
				}
			);
		}
		int boardwidth=board.getPreferredSize().width;
		// Resize status //
		status.setPreferredSize(new Dimension(boardwidth,statusheight));
		// Resize dbg //
		dbg.setPreferredSize(new Dimension(boardwidth,dbgheight));
		
		// Start the game //
		//Player 1's meeple position
		p1=0; q1=0;
		cells[p1][q1].add(meeple1);
		
		//Player 2's meeple position
		p2=n-1; q2=n-1;
		cells[p2][q2].add(meeple2);
		
		updateUI();
		game.requestFocus();	// to remove focus from form elements
		// Do time-consuming computation //
		new SwingWorker<Void,String>()
		{
			public Void doInBackground()
			{
				try { Thread.sleep(14000); } catch(InterruptedException e) { }
				return null;
			}
			
			public void done()
			{
				JDialog dialog=new JDialog(win,true);
				dialog.setMinimumSize(new Dimension(140,70));
				dialog.setLocationRelativeTo(win);
				dialog.add(new JLabel("Woke Up!"));
				dialog.setVisible(true);
				int cont=JOptionPane.showConfirmDialog(win,"Pick one!","Continue?",JOptionPane.YES_NO_OPTION);
				if( cont==JOptionPane.NO_OPTION ) win.dispose();
			}
		}.execute();
	}
	private void jump(int x,int y)
	{
		//Check position of current player//
		int currentX = isPlayer1Turn ? p1 : p2;
		int currentY = isPlayer1Turn ? q1 :q2;
		
		//Calculate distance between player and selected cell//
		int distX = Math.abs(x-currentX);
		int distY = Math.abs(y-currentY);
		boolean validColumn = (distX == 0 && distY > 0 && distY <= 2);
	    boolean validRow = (distY == 0 && distX > 0 && distX <= 2);
	    
	    //Display error message if step taken more than 2 cells away//
	    if (!validColumn && !validRow) {
	        print(dbg, "Invalid move! Max 2 steps in a straight line.");
	        return; 
	    }
		print(dbg, "");
		
		//Cannot land on other player's spot//
		if (isPlayer1Turn && x == p2 && y == q2) return;
		if (!isPlayer1Turn && x == p1 && y == q1) return;
		
		//Grab points from cell//
		int ptsCollected = 0;
		Component[] components = cells[x][y].getComponents();
		for (Component c : components) {
	        if (c instanceof JLabel) {
	            try {
	                ptsCollected = Integer.parseInt(((JLabel) c).getText());
	                
	                // 2. Add to the current player's score
	                if (isPlayer1Turn) {
	                    p1pts += ptsCollected;
	                    ptsonboard--;
	                } else {
	                    p2pts += ptsCollected;
	                    ptsonboard--;
	                }
	            } catch (NumberFormatException e) {}
	        }
		}
		cells[x][y].removeAll();
		
	    
		// Normal Move //
		if (isPlayer1Turn) {
			p1 = x; q1 = y;
        	cells[p1][q1].add(meeple1);
        } else {
        	p2 = x; q2 =y;
        	cells[p2][q2].add(meeple2);
        }
		
		// Record State //
		MoveState state = new MoveState(x, y, currentX, currentY, ptsCollected, isPlayer1Turn, movesLeft);
		//move made after undo, clear the other "redo" states
		if (currentState < history.size()) {
	        history.subList(currentState, history.size()).clear();
	    }
		
		if (currentState == history.size())
		{
			history.add(state);
		}
		else
		{
			history.set(history.size(), state);
		}
		
		currentState++;
		
		// Switch Turns //
		movesLeft--;
		if (movesLeft <= 0) {
			isPlayer1Turn = !isPlayer1Turn;
			movesLeft = 2;
		}
		
		updateUI();
		endGame();
		board.revalidate();	// redoes the layout of (board)
		board.repaint();	// redraws the contents of (board)
	}
	
	private void move(int dx,int dy)
	{
		if (isPlayer1Turn) {
			jump((p1+dx+n)%n,(q1+dy+n)%n);
		}
		else {
			jump((p2+dx+n)%n,(q2+dy+n)%n);
		}
	}
	
	private void undo()
	{
		if (currentState==0)
		{
			print(dbg, "Nothing to undo!");
	        return;
		}
		currentState--;
		MoveState prev = history.get(currentState);
		
		// Restore points back to board //
		if (prev.ptsCollected > 0)
		{
			JLabel num = new JLabel("" + prev.ptsCollected);
            num.setFont(new Font("Arial", Font.BOLD, 20));
            cells[prev.x][prev.y].add(num);
            ptsonboard++;
            //deduct points collected
            if (prev.isPlayer1Turn)
            {
            	p1pts -= prev.ptsCollected;
            }
            else
            {
            	p2pts -= prev.ptsCollected;
            }
		}
		// Move meeple back //
		if (prev.isPlayer1Turn)
		{
			p1 = prev.prevX; q1 = prev.prevY;
			cells[p1][q1].add(meeple1);
		}
		else
		{
			p2 = prev.prevX; q2 = prev.prevY;
			cells[p2][q2].add(meeple2);
		}
		// Restore turn state //
		isPlayer1Turn = prev.isPlayer1Turn;
		movesLeft = prev.movesLeft;
		updateUI();
	}
	
	private void redo() {
		if (currentState == history.size())
		{
			print(dbg, "Nothing to redo!");
	        return;
		}
		MoveState next = history.get(currentState);
		
		// Recollect points from board if any //
		cells[next.x][next.y].removeAll();
		if (next.ptsCollected > 0)
		{
			if (next.isPlayer1Turn)
			{
				p1pts += next.ptsCollected;
			}
			else
			{
				p2pts += next.ptsCollected;
			}
			ptsonboard++;
		}
		
		// Add back meeple //
		if (next.isPlayer1Turn)
		{
			p1 = next.x; q1 = next.y;
			cells[p1][q1].add(meeple1);
		}
		else
		{
			p2 = next.x; q2 = next.y;
			cells[p2][q2].add(meeple2);
		}
		
		currentState++;
		// Restore turn state //
		int tempMoves = next.movesLeft - 1;
	    if (tempMoves <= 0) {
	        isPlayer1Turn = !next.isPlayer1Turn;
	        movesLeft = 2;
	    } 
	    else 
	    {
	        isPlayer1Turn = next.isPlayer1Turn;
	        movesLeft = tempMoves;
	    }
	    
	    updateUI();
	}
	
	private void updateUI() {
	    String turnInfo = isPlayer1Turn ? "Player 1 (❌)" : "Player 2 (⭕)";
	    String html = "<html><center><table width='100%'>" +
	                  "<tr><td align='center'><b>P1 (❌):</b> " + p1pts + "</td>" +
	                  "<td align='center'><b>P2 (⭕):</b> " + p2pts + "</td></tr>" +
	                  "</table><br><font color='blue'>Turn: " + turnInfo + "</font> | Moves: " + movesLeft +
	                  "</center></html>";
	    
	    print(status, html);
	    board.revalidate();
	    board.repaint();
	}
	
	private void endGame()
	{
		if (ptsonboard==0)
		{
			String message;
		    if (p1pts > p2pts) {
		    	message = "Game Over! Player 1 (❌) Wins with " + p1pts + " points!";
		    } 
		    else if (p2pts > p1pts) {
		    	message = "Game Over! Player 2 (⭕) Wins with " + p2pts + " points!";
		    } 
		    else {
		    	message = "Game Over! It's a Draw! (" + p1pts + " each)";
		    }
		    print(status, message);
		    
		    //Display prompt//
		    int cont= JOptionPane.showConfirmDialog(win, message + 
		    		"\nWould you like to play again?", "Game Over", JOptionPane.YES_NO_OPTION);
		    
		    //Restart game//
		    if (cont == JOptionPane.YES_OPTION) {
		        init();
		    }
		    else { 
		    	win.dispose();
		    }
		}
	}
	
	
	private void setupKeyboardDispatcher() {
		KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(e -> {
			if (e.getID() == KeyEvent.KEY_PRESSED) {
				int code = e.getKeyCode();
				
				// Enter key starts new game
				if (code == 10 && control.isAncestorOf(e.getComponent())) { 
					init(); 
					return true; 
				}
				
				int dx = 0, dy = 0;
				switch (code) {
					case 37: dy = -1; break; // Left
					case 38: dx = -1; break; // Up
					case 39: dy = 1;  break; // Right
					case 40: dx = 1;  break; // Down
					default: return false;
				}
				move(dx, dy);
				return true;
			}
			return false;
		});
	}
	
	public static void main(String[] args)
	{
		SwingUtilities.invokeLater( new Runnable() { public void run() { new Swing(); } } );
	}
}
